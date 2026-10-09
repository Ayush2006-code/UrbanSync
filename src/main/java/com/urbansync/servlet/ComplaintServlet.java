package com.urbansync.servlet;

import com.urbansync.dto.Filters.ComplaintFilter;
import com.urbansync.dto.PageRequest;
import com.urbansync.util.Input;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * <pre>
 * GET  /api/complaints?q=&amp;status=&amp;category=&amp;priority=&amp;zoneId=&amp;openOnly=&amp;days=&amp;page=&amp;size=&amp;sort=&amp;dir=
 *                                     residents: own complaints only (enforced in the service)
 * POST /api/complaints                submit (RESIDENT)
 * GET  /api/complaints/counts         counts by status (own for residents)
 * GET  /api/complaints/{id}           detail + history (ownership checked)
 * POST /api/complaints/{id}/status    {status, note, resolutionNote}  (staff)
 * POST /api/complaints/{id}/priority  {priority}                       (staff)
 * POST /api/complaints/{id}/escalate  {severity, urgency, category}   (ADMIN)
 * </pre>
 */
@WebServlet(name = "ComplaintServlet", urlPatterns = {"/api/complaints", "/api/complaints/*"})
public class ComplaintServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is()) {
            Input in = params(req);
            ComplaintFilter filter = ComplaintFilter.from(in);
            PageRequest page = PageRequest.from(in);
            in.validate();
            ok(resp, app().complaints().search(user(req), filter, page));
        } else if (r.is("counts")) {
            ok(resp, app().complaints().statusCounts(user(req)));
        } else if (r.is("{id}")) {
            ok(resp, app().complaints().detail(user(req), r.id(0)));
        } else {
            super.doGet(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is()) {
            created(resp, app().complaints().submit(user(req), body(req)));
        } else if (r.is("{id}", "status")) {
            ok(resp, app().complaints().changeStatus(user(req), r.id(0), body(req)));
        } else if (r.is("{id}", "priority")) {
            ok(resp, app().complaints().changePriority(user(req), r.id(0), body(req)));
        } else if (r.is("{id}", "escalate")) {
            ok(resp, app().complaints().escalate(user(req), r.id(0), body(req)));
        } else {
            super.doPost(req, resp);
        }
    }
}
