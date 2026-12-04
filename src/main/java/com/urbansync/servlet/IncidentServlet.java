package com.urbansync.servlet;

import com.urbansync.dto.Filters.IncidentFilter;
import com.urbansync.dto.PageRequest;
import com.urbansync.util.Input;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * <pre>
 * GET    /api/incidents?q=&amp;status=&amp;scope=&amp;severity=&amp;category=&amp;zoneId=&amp;days=&amp;page=&amp;size=&amp;sort=&amp;dir=
 * POST   /api/incidents                  create
 * GET    /api/incidents/queue            PriorityQueue-based dispatch order
 * GET    /api/incidents/{id}             detail, history, assignments, suggestions
 * PUT    /api/incidents/{id}             edit details
 * POST   /api/incidents/{id}/status      {status, note}
 * POST   /api/incidents/{id}/priority    {severity, urgency, note}
 * DELETE /api/incidents/{id}             (ADMIN)
 * </pre>
 */
@WebServlet(name = "IncidentServlet", urlPatterns = {"/api/incidents", "/api/incidents/*"})
public class IncidentServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is()) {
            Input in = params(req);
            IncidentFilter filter = IncidentFilter.from(in);
            PageRequest page = PageRequest.from(in);
            in.validate();
            ok(resp, app().incidents().search(user(req), filter, page));
        } else if (r.is("queue")) {
            ok(resp, app().incidents().queue(user(req)));
        } else if (r.is("{id}")) {
            ok(resp, app().incidents().detail(user(req), r.id(0)));
        } else {
            super.doGet(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is()) {
            created(resp, app().incidents().create(user(req), body(req)));
        } else if (r.is("{id}", "status")) {
            ok(resp, app().incidents().changeStatus(user(req), r.id(0), body(req)));
        } else if (r.is("{id}", "priority")) {
            ok(resp, app().incidents().changePriority(user(req), r.id(0), body(req)));
        } else {
            super.doPost(req, resp);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is("{id}")) {
            ok(resp, app().incidents().update(user(req), r.id(0), body(req)));
        } else {
            super.doPut(req, resp);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is("{id}")) {
            app().incidents().delete(user(req), r.id(0));
            noContent(resp);
        } else {
            super.doDelete(req, resp);
        }
    }
}
