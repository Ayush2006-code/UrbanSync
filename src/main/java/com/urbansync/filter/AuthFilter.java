package com.urbansync.filter;

import com.urbansync.security.PageAccessRules;
import com.urbansync.security.SessionUser;
import com.urbansync.servlet.ApiServlet;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Authentication gate for {@code /api/*} and {@code /app/*}.
 *
 * <ul>
 *   <li>API: requests without a signed-in session get 401 JSON (except the public auth and
 *       health endpoints). Fine-grained permissions are checked by each service.</li>
 *   <li>Pages: signed-out users are redirected to the login page; signed-in users who open a
 *       page their role may not use get 403. Protected pages are never cached by the browser.</li>
 * </ul>
 */
public class AuthFilter extends HttpFilter {

    static final Set<String> PUBLIC_API = Set.of("/api/auth/csrf", "/api/auth/login", "/api/auth/forgot",
            "/api/auth/reset", "/api/auth/me", "/api/health");

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        String path = req.getRequestURI().substring(req.getContextPath().length());
        SessionUser user = ApiServlet.currentUser(req);

        if (path.startsWith("/api/")) {
            if (user == null && !PUBLIC_API.contains(path)) {
                ApiServlet.writeError(resp, 401, "UNAUTHENTICATED", "Your session has expired. Please sign in again.", null);
                return;
            }
            chain.doFilter(req, resp);
            return;
        }

        if (path.startsWith("/app/")) {
            resp.setHeader("Cache-Control", "no-store");
            if (user == null) {
                String next = URLEncoder.encode(path, StandardCharsets.UTF_8);
                resp.sendRedirect(req.getContextPath() + "/login.html?next=" + next);
                return;
            }
            if (PageAccessRules.isKnownPage(path) && !PageAccessRules.canOpen(user.role(), path)) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        }
        chain.doFilter(req, resp);
    }
}
