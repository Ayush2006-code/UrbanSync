package com.urbansync.filter;

import com.urbansync.model.Role;
import com.urbansync.security.SessionUser;
import com.urbansync.servlet.ApiServlet;
import com.urbansync.testsupport.FakeHttp;
import com.urbansync.testsupport.FakeHttp.Chain;
import com.urbansync.testsupport.FakeHttp.Request;
import com.urbansync.testsupport.FakeHttp.Response;
import com.urbansync.testsupport.FakeHttp.Session;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityFiltersTest {

    static Session session(Role role) {
        Session s = new Session();
        s.attributes.put(ApiServlet.SESSION_USER, new SessionUser(3, "u@test", "U", role, null, "system"));
        s.attributes.put(ApiServlet.SESSION_CSRF, "csrf-token-123");
        return s;
    }

    static Response run(jakarta.servlet.Filter filter, Request req, Chain chain) throws Exception {
        filter.init(FakeHttp.filterConfig(FakeHttp.context(new HashMap<>())));
        Response resp = new Response();
        filter.doFilter(req.proxy(), resp.proxy(), chain.proxy());
        return resp;
    }

    @Test
    void apiWithoutSessionGets401JsonAndChainStops() throws Exception {
        Chain chain = new Chain();
        Response resp = run(new AuthFilter(), Request.of("GET", "/api/incidents", null), chain);
        assertEquals(401, resp.status);
        assertFalse(chain.called.get());
        assertTrue(resp.body().contains("\"UNAUTHENTICATED\""));
    }

    @Test
    void publicAuthEndpointsPassWithoutSession() throws Exception {
        for (String path : new String[]{"/api/auth/login", "/api/auth/csrf", "/api/health"}) {
            Chain chain = new Chain();
            run(new AuthFilter(), Request.of("POST", path, null), chain);
            assertTrue(chain.called.get(), path);
        }
    }

    @Test
    void protectedPageRedirectsSignedOutUserToLogin() throws Exception {
        Chain chain = new Chain();
        Response resp = run(new AuthFilter(), Request.of("GET", "/app/dashboard.html", null), chain);
        assertEquals("/urbansync/login.html?next=%2Fapp%2Fdashboard.html", resp.redirect);
        assertFalse(chain.called.get());
    }

    @Test
    void residentOpeningAStaffPageGets403() throws Exception {
        Chain chain = new Chain();
        Response resp = run(new AuthFilter(), Request.of("GET", "/app/incidents.html", null).with(session(Role.RESIDENT)), chain);
        assertEquals(403, resp.sentError);
        assertFalse(chain.called.get());
    }

    @Test
    void plannerOpeningUsersPageGets403ButDashboardPasses() throws Exception {
        Response denied = run(new AuthFilter(), Request.of("GET", "/app/users.html", null).with(session(Role.PLANNER)), new Chain());
        assertEquals(403, denied.sentError);
        Chain chain = new Chain();
        Response ok = run(new AuthFilter(), Request.of("GET", "/app/dashboard.html", null).with(session(Role.PLANNER)), chain);
        assertTrue(chain.called.get());
        assertNull(ok.sentError);
        assertEquals("no-store", ok.headers.get("Cache-Control"));
    }

    @Test
    void stateChangingRequestWithoutCsrfTokenIsRejected() throws Exception {
        Chain chain = new Chain();
        Response resp = run(new CsrfFilter(), Request.of("POST", "/api/incidents", null).with(session(Role.ADMIN)), chain);
        assertEquals(403, resp.status);
        assertTrue(resp.body().contains("CSRF_REJECTED"));
        assertFalse(chain.called.get());
    }

    @Test
    void wrongCsrfTokenIsRejectedAndCorrectOneAccepted() throws Exception {
        Chain bad = new Chain();
        run(new CsrfFilter(), Request.of("DELETE", "/api/incidents", "/4").with(session(Role.ADMIN))
                .header(CsrfFilter.HEADER, "csrf-token-124"), bad);
        assertFalse(bad.called.get());
        Chain good = new Chain();
        run(new CsrfFilter(), Request.of("DELETE", "/api/incidents", "/4").with(session(Role.ADMIN))
                .header(CsrfFilter.HEADER, "csrf-token-123"), good);
        assertTrue(good.called.get());
    }

    @Test
    void safeMethodsSkipCsrf() throws Exception {
        Chain chain = new Chain();
        run(new CsrfFilter(), Request.of("GET", "/api/incidents", null), chain);
        assertTrue(chain.called.get());
    }

    @Test
    void securityHeadersAreAlwaysSet() throws Exception {
        Response resp = run(new SecurityHeadersFilter(), Request.of("GET", "/login.html", null), new Chain());
        assertTrue(resp.headers.get("Content-Security-Policy").contains("script-src 'self'"));
        assertEquals("nosniff", resp.headers.get("X-Content-Type-Options"));
        assertEquals("DENY", resp.headers.get("X-Frame-Options"));
    }
}
