package com.urbansync.servlet;

import com.urbansync.model.AlertEnums;
import com.urbansync.dto.Filters.ActivityFilter;
import com.urbansync.dto.PageRequest;
import com.urbansync.util.Input;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Alerts and the activity log.
 *
 * <pre>
 * GET  /api/alerts?history=true&amp;severity=   alerts visible to the user (history: ADMIN only)
 * GET  /api/alerts/unread-count
 * POST /api/alerts                           create manual alert (ADMIN)
 * POST /api/alerts/read-all
 * POST /api/alerts/{id}/read
 * POST /api/alerts/{id}/deactivate           (ADMIN)
 * GET  /api/activity?q=&amp;entityType=&amp;days=&amp;page=&amp;size=   (ADMIN: all; PLANNER: operational)
 * </pre>
 */
@WebServlet(name = "AlertServlet", urlPatterns = {"/api/alerts", "/api/alerts/*", "/api/activity"})
public class AlertServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if ("/api/activity".equals(req.getServletPath())) {
            Input in = params(req);
            ActivityFilter filter = ActivityFilter.from(in);
            PageRequest page = PageRequest.from(in);
            in.validate();
            ok(resp, app().activity().search(user(req), filter, page));
            return;
        }
        Route r = route(req);
        if (r.is()) {
            Input in = params(req);
            Boolean history = in.bool("history", "History", false);
            AlertEnums.Severity severity = in.enumValue("severity", "Severity", AlertEnums.Severity.class, false);
            in.validate();
            ok(resp, app().alerts().list(user(req), Boolean.TRUE.equals(history), severity, 100));
        } else if (r.is("unread-count")) {
            ok(resp, map("unread", app().alerts().unreadCount(user(req))));
        } else {
            super.doGet(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if ("/api/activity".equals(req.getServletPath())) {
            super.doPost(req, resp);
            return;
        }
        Route r = route(req);
        if (r.is()) {
            created(resp, app().alerts().create(user(req), body(req)));
        } else if (r.is("read-all")) {
            ok(resp, map("marked", app().alerts().markAllRead(user(req))));
        } else if (r.is("{id}", "read")) {
            app().alerts().markRead(user(req), r.id(0));
            noContent(resp);
        } else if (r.is("{id}", "deactivate")) {
            app().alerts().deactivate(user(req), r.id(0));
            noContent(resp);
        } else {
            super.doPost(req, resp);
        }
    }
}
