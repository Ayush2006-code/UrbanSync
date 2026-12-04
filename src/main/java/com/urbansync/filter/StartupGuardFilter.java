package com.urbansync.filter;

import com.urbansync.config.AppBootstrap;
import com.urbansync.servlet.ApiServlet;
import com.urbansync.util.Strings;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;

/**
 * When the application could not start (missing configuration, database unreachable,
 * schema not installed) every request receives a clear 503 diagnostic instead of
 * obscure errors. Static assets and the health endpoint stay available.
 */
public class StartupGuardFilter extends HttpFilter {

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        Object attribute = getServletContext().getAttribute(AppBootstrap.ATTRIBUTE);
        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (!(attribute instanceof AppBootstrap bootstrap)) {
            chain.doFilter(req, resp);
            return;
        }
        bootstrap.retryIfDue();
        if (bootstrap.isReady() || path.startsWith("/assets/") || path.equals("/api/health")) {
            chain.doFilter(req, resp);
            return;
        }
        String message = bootstrap.failureMessage();
        if (path.startsWith("/api/")) {
            ApiServlet.writeError(resp, 503, "CONFIGURATION_ERROR", "UrbanSync is not ready: " + message, null);
            return;
        }
        resp.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        resp.setContentType("text/html;charset=UTF-8");
        resp.setHeader("Retry-After", "15");
        PrintWriter out = resp.getWriter();
        out.write("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><title>UrbanSync — setup needed</title>"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<link rel=\"stylesheet\" href=\"" + req.getContextPath() + "/assets/css/app.css\"></head>"
                + "<body class=\"standalone\"><main class=\"standalone-card\" role=\"main\">"
                + "<h1>UrbanSync is not ready yet</h1>"
                + "<p class=\"lead\">The application started, but it cannot serve requests until this is fixed:</p>"
                + "<pre class=\"diagnostic\">" + Strings.escapeHtml(message) + "</pre>"
                + "<p>See <code>docs/deployment.md</code>. The application retries automatically every 15 seconds; "
                + "reload this page after fixing the problem.</p></main></body></html>");
        out.flush();
    }
}
