package com.urbansync.servlet;

import com.urbansync.util.Input;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * <pre>
 * GET /api/dashboard/summary?days=7|14|30   staff city overview
 * GET /api/dashboard/public                 public city information (all roles)
 * GET /api/reference                        zones, roads and enum values for forms
 * GET /api/twin                             digital twin data (staff)
 * </pre>
 */
@WebServlet(name = "DashboardServlet", urlPatterns = {"/api/dashboard/*", "/api/reference", "/api/twin"})
public class DashboardServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String servletPath = req.getServletPath();
        if ("/api/reference".equals(servletPath)) {
            ok(resp, app().reference().reference(user(req)));
            return;
        }
        if ("/api/twin".equals(servletPath)) {
            ok(resp, app().twin().twin(user(req)));
            return;
        }
        Route r = route(req);
        if (r.is("summary")) {
            Input in = params(req);
            Integer days = in.integer("days", "Date range", false, 7, 90);
            in.validate();
            ok(resp, app().dashboard().summary(user(req), days == null ? 14 : days));
        } else if (r.is("public")) {
            ok(resp, app().dashboard().publicInfo(user(req)));
        } else {
            super.doGet(req, resp);
        }
    }
}
