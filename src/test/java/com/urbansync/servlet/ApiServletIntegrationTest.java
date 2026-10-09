package com.urbansync.servlet;

import com.urbansync.config.AppBootstrap;
import com.urbansync.config.AppConfig;
import com.urbansync.config.AppContext;
import com.urbansync.model.Role;
import com.urbansync.security.SessionUser;
import com.urbansync.testsupport.FakeHttp;
import com.urbansync.testsupport.FakeHttp.Request;
import com.urbansync.testsupport.FakeHttp.Response;
import com.urbansync.testsupport.FakeHttp.Session;
import com.urbansync.testsupport.FakeJdbc;
import jakarta.servlet.http.HttpServlet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Servlet-level tests without Tomcat or MySQL. The AppContext is wired to a DataSource that
 * fails the test if touched — proving these requests are rejected BEFORE any data access.
 */
class ApiServletIntegrationTest {

    private final Map<String, Object> attributes = new HashMap<>();
    private AppContext app;

    @BeforeEach
    void setUp() {
        AppConfig config = AppConfig.load(name -> switch (name) {
            case "URBANSYNC_DB_URL" -> "jdbc:mysql://localhost:3306/none";
            case "URBANSYNC_DB_USER" -> "test";
            case "URBANSYNC_DB_PASSWORD" -> "test";
            default -> null;
        }, name -> null);
        app = new AppContext(config, FakeJdbc.unusable(), 4, null);
        AppBootstrap bootstrap = new AppBootstrap(() -> app);
        bootstrap.start();
        attributes.put(AppBootstrap.ATTRIBUTE, bootstrap);
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    private Response call(HttpServlet servlet, Request req) throws Exception {
        servlet.init(FakeHttp.servletConfig(FakeHttp.context(attributes)));
        Response resp = new Response();
        java.lang.reflect.Method service = HttpServlet.class.getDeclaredMethod("service",
                jakarta.servlet.http.HttpServletRequest.class, jakarta.servlet.http.HttpServletResponse.class);
        service.setAccessible(true);
        service.invoke(servlet, req.proxy(), resp.proxy());
        return resp;
    }

    static Session as(Role role) {
        Session s = new Session();
        s.attributes.put(ApiServlet.SESSION_USER, new SessionUser(3, "u@test", "U", role, null, "system"));
        return s;
    }

    @Test
    void residentCannotExportIncidentCsv() throws Exception {
        Response r = call(new ReportServlet(), Request.of("GET", "/api/reports", "/incidents.csv").with(as(Role.RESIDENT)));
        assertEquals(403, r.status);
        assertTrue(r.body().contains("\"FORBIDDEN\""));
    }

    @Test
    void residentCannotListIncidents() throws Exception {
        Response r = call(new IncidentServlet(), Request.of("GET", "/api/incidents", null).with(as(Role.RESIDENT)));
        assertEquals(403, r.status);
    }

    @Test
    void plannerCannotAssignResources() throws Exception {
        Response r = call(new ResourceServlet(), Request.of("POST", "/api/resources", "/7/assign")
                .with(as(Role.PLANNER)).json("{\"incidentId\":1}"));
        assertEquals(403, r.status);
    }

    @Test
    void plannerCannotManageUsers() throws Exception {
        Response r = call(new AdminServlet(), Request.of("GET", "/api/admin", "/users").with(as(Role.PLANNER)));
        assertEquals(403, r.status);
    }

    @Test
    void missingSessionGives401() throws Exception {
        Response r = call(new DashboardServlet(), Request.of("GET", "/api/dashboard", "/summary"));
        assertEquals(401, r.status);
    }

    @Test
    void unknownRouteAndBadIdGive404Json() throws Exception {
        assertEquals(404, call(new IncidentServlet(), Request.of("GET", "/api/incidents", "/abc").with(as(Role.ADMIN))).status);
        Response r = call(new ComplaintServlet(), Request.of("GET", "/api/complaints", "/1/nothing").with(as(Role.ADMIN)));
        assertEquals(404, r.status);
        assertTrue(r.body().contains("\"NOT_FOUND\""));
    }

    @Test
    void invalidJsonBodyGives400() throws Exception {
        Response r = call(new IncidentServlet(), Request.of("POST", "/api/incidents", null).with(as(Role.ADMIN)).json("{bad json"));
        assertEquals(400, r.status);
        assertTrue(r.body().contains("VALIDATION_FAILED"));
    }

    @Test
    void invalidFilterParametersGive400BeforeDataAccess() throws Exception {
        Response r = call(new IncidentServlet(), Request.of("GET", "/api/incidents", null).with(as(Role.ADMIN))
                .param("severity", "APOCALYPTIC").param("size", "100000"));
        assertEquals(400, r.status);
        assertTrue(r.body().contains("\"severity\""));
    }

    @Test
    void nonJsonContentTypeIsRejected() throws Exception {
        Request req = Request.of("POST", "/api/incidents", null).with(as(Role.ADMIN));
        req.body = "title=x";
        req.contentType = "application/x-www-form-urlencoded";
        assertEquals(400, call(new IncidentServlet(), req).status);
    }

    @Test
    void healthReportsUpWhenInitialised() throws Exception {
        Response r = call(new HealthServlet(), Request.of("GET", "/api/health", null));
        assertEquals(200, r.status);
        assertTrue(r.body().contains("\"UP\""));
    }

    @Test
    void csrfEndpointCreatesSessionAndToken() throws Exception {
        Request req = Request.of("GET", "/api/auth", "/csrf");
        Response r = call(new AuthServlet(), req);
        assertEquals(200, r.status);
        assertTrue(r.body().matches("\\{\"csrfToken\":\"[A-Za-z0-9_-]{43}\"}"));
        assertTrue(req.session.attributes.containsKey(ApiServlet.SESSION_CSRF));
    }
}
