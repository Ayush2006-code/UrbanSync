package com.urbansync.servlet;

import com.urbansync.config.AppContext;
import com.urbansync.security.SecurityTokens;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Input;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Authentication endpoints.
 *
 * <pre>
 * GET  /api/auth/csrf     issue a CSRF token (creates an anonymous session)
 * GET  /api/auth/me       current user (401 when signed out)
 * POST /api/auth/login    {email, password}
 * POST /api/auth/logout
 * POST /api/auth/forgot   {email}              always answers with the same message
 * POST /api/auth/reset    {token, newPassword}
 * </pre>
 */
@WebServlet(name = "AuthServlet", urlPatterns = "/api/auth/*")
public class AuthServlet extends ApiServlet {

    public static final int SESSION_TIMEOUT_SECONDS = 30 * 60;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is("csrf")) {
            ok(resp, map("csrfToken", ensureCsrfToken(req.getSession(true))));
        } else if (r.is("me")) {
            SessionUser user = user(req);
            ok(resp, map("user", user, "csrfToken", ensureCsrfToken(req.getSession(true))));
        } else {
            super.doGet(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        AppContext app = app();
        if (r.is("login")) {
            Input in = body(req);
            String email = in.text("email", "Email", true, 190);
            String password = in.secret("password", "Password", true);
            in.validate();
            SessionUser user = app.auth().login(email, password);

            // Session fixation protection: a fresh session id after authentication.
            HttpSession session = req.getSession(true);
            req.changeSessionId();
            session.setAttribute(SESSION_USER, user);
            session.setMaxInactiveInterval(SESSION_TIMEOUT_SECONDS);
            String csrf = rotateCsrfToken(session);
            ok(resp, map("user", user, "csrfToken", csrf));
        } else if (r.is("logout")) {
            HttpSession session = req.getSession(false);
            if (session != null) {
                app.auth().logout(currentUser(req));
                session.invalidate();
            }
            noContent(resp);
        } else if (r.is("forgot")) {
            Input in = body(req);
            String email = in.text("email", "Email", true, 190);
            in.validate();
            app.auth().requestPasswordReset(email, baseUrl(req, app));
            ok(resp, map("message", "If an account exists for that address, a reset link has been issued. "
                    + "It is valid for 30 minutes."));
        } else if (r.is("reset")) {
            Input in = body(req);
            String token = in.text("token", "Token", true, 200);
            String password = in.secret("newPassword", "New password", true);
            in.validate();
            app.auth().resetPassword(token, password);
            ok(resp, map("message", "Your password has been changed. You can now sign in."));
        } else {
            super.doPost(req, resp);
        }
    }

    /** Public base URL used in reset links: URBANSYNC_BASE_URL when set, otherwise derived from the request. */
    static String baseUrl(HttpServletRequest req, AppContext app) {
        String configured = app.config().baseUrl();
        if (configured != null) {
            return configured;
        }
        int port = req.getServerPort();
        boolean defaultPort = ("http".equals(req.getScheme()) && port == 80) || ("https".equals(req.getScheme()) && port == 443);
        return req.getScheme() + "://" + req.getServerName() + (defaultPort ? "" : ":" + port) + req.getContextPath();
    }

    public static String ensureCsrfToken(HttpSession session) {
        Object token = session.getAttribute(SESSION_CSRF);
        if (token instanceof String s) {
            return s;
        }
        return rotateCsrfToken(session);
    }

    public static String rotateCsrfToken(HttpSession session) {
        String token = SecurityTokens.newToken();
        session.setAttribute(SESSION_CSRF, token);
        return token;
    }
}
