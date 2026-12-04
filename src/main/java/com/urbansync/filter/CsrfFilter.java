package com.urbansync.filter;

import com.urbansync.security.SecurityTokens;
import com.urbansync.servlet.ApiServlet;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Set;

/**
 * CSRF protection (synchroniser token pattern) for every state-changing API request,
 * including login. The token lives in the server-side session and must be echoed in the
 * {@code X-CSRF-Token} header; a cross-site form cannot read it, so it cannot forge requests.
 * Comparison is constant-time. Combined with SameSite=Lax session cookies.
 */
public class CsrfFilter extends HttpFilter {

    public static final String HEADER = "X-CSRF-Token";
    static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        if (SAFE_METHODS.contains(req.getMethod())) {
            chain.doFilter(req, resp);
            return;
        }
        HttpSession session = req.getSession(false);
        Object expected = session == null ? null : session.getAttribute(ApiServlet.SESSION_CSRF);
        String supplied = req.getHeader(HEADER);
        if (!(expected instanceof String token) || !SecurityTokens.constantTimeEquals(token, supplied)) {
            ApiServlet.writeError(resp, 403, "CSRF_REJECTED",
                    "Your session token is missing or out of date. Please reload the page and try again.", null);
            return;
        }
        chain.doFilter(req, resp);
    }
}
