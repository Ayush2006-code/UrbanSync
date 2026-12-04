package com.urbansync.servlet;

import com.urbansync.config.AppBootstrap;
import com.urbansync.config.AppContext;
import com.urbansync.exception.AuthenticationException;
import com.urbansync.exception.ConfigurationException;
import com.urbansync.exception.NotFoundException;
import com.urbansync.exception.UrbanSyncException;
import com.urbansync.exception.ValidationException;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Input;
import com.urbansync.util.Json;
import com.urbansync.util.JsonParser;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Base class of all JSON API servlets.
 *
 * <p>It centralises: access to the {@link AppContext}, the session user, JSON body parsing
 * with a size limit, JSON responses, and error translation. Any {@link UrbanSyncException}
 * becomes its declared HTTP status with a safe message; any other exception becomes a
 * generic 500 with a reference id — the stack trace goes to the server log only.</p>
 */
public abstract class ApiServlet extends HttpServlet {

    public static final String SESSION_USER = "urbansync.user";
    public static final String SESSION_CSRF = "urbansync.csrf";
    static final int MAX_BODY_CHARS = 64 * 1024;

    private static final Logger LOG = Logger.getLogger(ApiServlet.class.getName());

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setCharacterEncoding("UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        try {
            super.service(req, resp);
        } catch (UrbanSyncException e) {
            writeError(resp, e);
        } catch (RuntimeException e) {
            String reference = UUID.randomUUID().toString().substring(0, 8);
            LOG.log(Level.SEVERE, "Unhandled error [" + reference + "] " + req.getMethod() + " "
                    + req.getRequestURI(), e);
            writeError(resp, 500, "INTERNAL_ERROR",
                    "Something went wrong. Please try again. (Reference " + reference + ")", null);
        }
    }

    /** Unknown paths and methods answer 404 in JSON instead of Tomcat's HTML pages. */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        throw new NotFoundException("Not found.");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        throw new NotFoundException("Not found.");
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        throw new NotFoundException("Not found.");
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        throw new NotFoundException("Not found.");
    }

    // ----- context and user ------------------------------------------------------------------

    protected AppContext app() {
        Object bootstrap = getServletContext().getAttribute(AppBootstrap.ATTRIBUTE);
        if (!(bootstrap instanceof AppBootstrap b)) {
            throw new ConfigurationException("The application has not been initialised.");
        }
        return b.context();
    }

    /** The signed-in user, or null. */
    public static SessionUser currentUser(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object user = session.getAttribute(SESSION_USER);
        return user instanceof SessionUser su ? su : null;
    }

    /** The signed-in user; 401 when there is none. */
    protected static SessionUser user(HttpServletRequest req) {
        SessionUser user = currentUser(req);
        if (user == null) {
            throw new AuthenticationException("Your session has expired. Please sign in again.");
        }
        return user;
    }

    // ----- input -----------------------------------------------------------------------------

    protected static Route route(HttpServletRequest req) {
        return Route.of(req.getPathInfo());
    }

    protected static Input params(HttpServletRequest req) {
        return Input.ofParams(req.getParameterMap());
    }

    /** Parses a JSON object body (max 64 KB). */
    protected static Input body(HttpServletRequest req) throws IOException {
        return Input.of(bodyMap(req));
    }

    protected static Map<String, Object> bodyMap(HttpServletRequest req) throws IOException {
        String contentType = req.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("application/json")) {
            throw new ValidationException("Requests must be sent as application/json.");
        }
        if (req.getContentLength() > MAX_BODY_CHARS * 4) {
            throw new ValidationException("The request body is too large.");
        }
        req.setCharacterEncoding("UTF-8");
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = req.getReader()) {
            char[] buffer = new char[4096];
            int n;
            while ((n = reader.read(buffer)) != -1) {
                sb.append(buffer, 0, n);
                if (sb.length() > MAX_BODY_CHARS) {
                    throw new ValidationException("The request body is too large.");
                }
            }
        }
        return JsonParser.parseObject(sb.toString());
    }

    // ----- output ----------------------------------------------------------------------------

    protected static void ok(HttpServletResponse resp, Object body) throws IOException {
        json(resp, HttpServletResponse.SC_OK, body);
    }

    protected static void created(HttpServletResponse resp, Object body) throws IOException {
        json(resp, HttpServletResponse.SC_CREATED, body);
    }

    protected static void noContent(HttpServletResponse resp) {
        resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    protected static void json(HttpServletResponse resp, int status, Object body) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.write(Json.stringify(body));
        out.flush();
    }

    /** Small helper for {"key": value, ...} responses. */
    protected static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            m.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return m;
    }

    public static void writeError(HttpServletResponse resp, UrbanSyncException e) throws IOException {
        Map<String, String> fields = e instanceof ValidationException ve && !ve.getFieldErrors().isEmpty()
                ? ve.getFieldErrors() : null;
        writeError(resp, e.httpStatus(), e.errorCode(), e.getMessage(), fields);
    }

    public static void writeError(HttpServletResponse resp, int status, String code, String message,
                                  Map<String, String> fields) throws IOException {
        if (resp.isCommitted()) {
            LOG.warning("Response already committed; could not send error " + code);
            return;
        }
        resp.resetBuffer(); // keeps the security headers set by filters
        resp.setCharacterEncoding("UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        if (fields != null) {
            error.put("fields", fields);
        }
        json(resp, status, Map.of("error", error));
    }
}
