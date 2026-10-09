package com.urbansync.servlet;

import com.urbansync.config.AppBootstrap;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * {@code GET /api/health} — public liveness check for deployment platforms.
 * Returns 200 {"status":"UP"} when the application and database are initialised,
 * 503 {"status":"DOWN"} otherwise. It never reveals configuration details.
 */
@WebServlet(name = "HealthServlet", urlPatterns = "/api/health")
public class HealthServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Object attribute = getServletContext().getAttribute(AppBootstrap.ATTRIBUTE);
        boolean ready = attribute instanceof AppBootstrap b && b.isReady();
        json(resp, ready ? 200 : 503, map("status", ready ? "UP" : "DOWN", "application", "UrbanSync"));
    }
}
