package com.urbansync.servlet;

import com.urbansync.dto.Filters.ResourceFilter;
import com.urbansync.util.Input;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * <pre>
 * GET  /api/resources?q=&amp;type=&amp;status=&amp;zoneId=
 * POST /api/resources                     create (ADMIN)
 * GET  /api/resources/readiness           readiness and utilisation
 * GET  /api/resources/{id}                detail and assignment history
 * PUT  /api/resources/{id}                edit (ADMIN)
 * POST /api/resources/{id}/status         {status, note}  AVAILABLE/MAINTENANCE/OFFLINE (ADMIN)
 * POST /api/resources/{id}/assign         {incidentId}    (ADMIN, transactional)
 * POST /api/resources/{id}/release        {note}          (ADMIN, transactional)
 * </pre>
 */
@WebServlet(name = "ResourceServlet", urlPatterns = {"/api/resources", "/api/resources/*"})
public class ResourceServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is()) {
            Input in = params(req);
            ResourceFilter filter = ResourceFilter.from(in);
            in.validate();
            ok(resp, app().resources().search(user(req), filter));
        } else if (r.is("readiness")) {
            ok(resp, app().resources().readiness(user(req)));
        } else if (r.is("{id}")) {
            ok(resp, app().resources().detail(user(req), r.id(0)));
        } else {
            super.doGet(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is()) {
            created(resp, app().resources().create(user(req), body(req)));
        } else if (r.is("{id}", "status")) {
            ok(resp, app().resources().changeStatus(user(req), r.id(0), body(req)));
        } else if (r.is("{id}", "assign")) {
            ok(resp, app().resources().assign(user(req), r.id(0), body(req)));
        } else if (r.is("{id}", "release")) {
            ok(resp, app().resources().release(user(req), r.id(0), body(req)));
        } else {
            super.doPost(req, resp);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is("{id}")) {
            ok(resp, app().resources().update(user(req), r.id(0), body(req)));
        } else {
            super.doPut(req, resp);
        }
    }
}
