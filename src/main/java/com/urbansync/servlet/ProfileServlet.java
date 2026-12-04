package com.urbansync.servlet;

import com.urbansync.model.User;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Input;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * The signed-in user's own account.
 *
 * <pre>
 * GET  /api/profile               profile
 * PUT  /api/profile               {fullName, phone, homeZoneId}
 * PUT  /api/profile/preferences   {theme, compactTables}
 * POST /api/profile/password      {currentPassword, newPassword}
 * </pre>
 */
@WebServlet(name = "ProfileServlet", urlPatterns = {"/api/profile", "/api/profile/*"})
public class ProfileServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!route(req).is()) {
            super.doGet(req, resp);
            return;
        }
        ok(resp, app().users().profile(user(req)));
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        SessionUser user = user(req);
        if (r.is()) {
            User updated = app().users().updateProfile(user, body(req));
            req.getSession().setAttribute(SESSION_USER, user.withProfile(updated.getFullName(), updated.getHomeZoneId()));
            ok(resp, updated);
        } else if (r.is("preferences")) {
            User updated = app().users().updatePreferences(user, body(req));
            req.getSession().setAttribute(SESSION_USER, user.withTheme(updated.getTheme()));
            ok(resp, updated);
        } else {
            super.doPut(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!route(req).is("password")) {
            super.doPost(req, resp);
            return;
        }
        Input in = body(req);
        String current = in.secret("currentPassword", "Current password", true);
        String next = in.secret("newPassword", "New password", true);
        in.validate();
        app().auth().changePassword(user(req), current, next);
        ok(resp, map("message", "Password changed."));
    }
}
