package com.urbansync.servlet;

import com.urbansync.util.Strings;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;

/**
 * Friendly HTML error pages (403, 404, 500) used by web.xml {@code <error-page>}. Rendered
 * by a servlet so links include the correct context path. Never shows exception details.
 */
@WebServlet(name = "ErrorPageServlet", urlPatterns = "/error/*")
public class ErrorPageServlet extends HttpServlet {

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Object attr = req.getAttribute("jakarta.servlet.error.status_code");
        int code = attr instanceof Integer i ? i : parse(req.getPathInfo());
        String title;
        String message;
        switch (code) {
            case 403 -> {
                title = "You do not have access to this page";
                message = "Your account's role cannot open this page. Use the navigation to reach the pages available to you.";
            }
            case 404 -> {
                title = "Page not found";
                message = "The address may be mistyped, or the page may have moved.";
            }
            default -> {
                code = 500;
                title = "Something went wrong";
                message = "The server could not complete the request. The problem has been logged; please try again in a moment.";
            }
        }
        String home = req.getContextPath() + "/login.html";
        resp.setStatus(code);
        resp.setContentType("text/html;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        PrintWriter out = resp.getWriter();
        out.write("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>" + Strings.escapeHtml(title) + " – UrbanSync</title>"
                + "<link rel=\"stylesheet\" href=\"" + Strings.escapeHtml(req.getContextPath()) + "/assets/css/app.css\">"
                + "</head><body class=\"standalone\"><main class=\"standalone-card\">"
                + "<div class=\"big-code\">" + code + "</div><h1>" + Strings.escapeHtml(title) + "</h1>"
                + "<p class=\"lead\">" + Strings.escapeHtml(message) + "</p>"
                + "<p><a class=\"btn btn-primary\" href=\"" + Strings.escapeHtml(home) + "\">Go to UrbanSync</a></p>"
                + "</main></body></html>");
        out.flush();
    }

    private static int parse(String pathInfo) {
        try {
            return Integer.parseInt(pathInfo == null ? "404" : pathInfo.replace("/", ""));
        } catch (NumberFormatException e) {
            return 404;
        }
    }
}
