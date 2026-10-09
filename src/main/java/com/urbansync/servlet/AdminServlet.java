package com.urbansync.servlet;

import com.urbansync.config.AppContext;
import com.urbansync.util.Input;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Administration (ADMIN only; enforced in the services).
 *
 * <pre>
 * GET  /api/admin/users
 * POST /api/admin/users                     {email, fullName, role, phone, homeZoneId, password}
 * POST /api/admin/users/{id}/access         {role, active}
 * POST /api/admin/users/{id}/reset-link     returns a one-time password reset link
 * GET  /api/admin/settings
 * PUT  /api/admin/settings/{key}            {value}
 * </pre>
 */
@WebServlet(name = "AdminServlet", urlPatterns = "/api/admin/*")
public class AdminServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is("users")) {
            ok(resp, app().users().list(user(req)));
        } else if (r.is("settings")) {
            ok(resp, app().settings().list(user(req)));
        } else {
            super.doGet(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        AppContext app = app();
        if (r.is("users")) {
            created(resp, app.users().create(user(req), body(req)));
        } else if (r.is("users", "{id}", "access")) {
            ok(resp, app.users().updateAccess(user(req), r.id(1), body(req)));
        } else if (r.is("users", "{id}", "reset-link")) {
            String link = app.auth().adminCreateResetLink(user(req), r.id(1), AuthServlet.baseUrl(req, app));
            ok(resp, map("link", link, "expiresInMinutes", 30));
        } else {
            super.doPost(req, resp);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is("settings", "{name}")) {
            Input in = body(req);
            String value = in.text("value", "Value", true, 255);
            in.validate();
            ok(resp, app().settings().update(user(req), r.segment(1), value));
        } else {
            super.doPut(req, resp);
        }
    }
}
