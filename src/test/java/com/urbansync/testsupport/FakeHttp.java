package com.urbansync.testsupport;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Minimal in-memory Servlet API objects built with dynamic proxies, so filters and servlets
 * can be exercised without a running Tomcat. Only the methods UrbanSync uses are modelled;
 * every other method returns a neutral default.
 */
public final class FakeHttp {

    private FakeHttp() {
    }

    /** A session backed by a map. */
    public static final class Session {
        public final Map<String, Object> attributes = new HashMap<>();
        public boolean invalidated;
        public String id = "S1";

        public HttpSession proxy() {
            return (HttpSession) Proxy.newProxyInstance(FakeHttp.class.getClassLoader(), new Class<?>[]{HttpSession.class},
                    (p, m, a) -> switch (m.getName()) {
                        case "getAttribute" -> attributes.get((String) a[0]);
                        case "setAttribute" -> {
                            attributes.put((String) a[0], a[1]);
                            yield null;
                        }
                        case "removeAttribute" -> attributes.remove((String) a[0]);
                        case "invalidate" -> {
                            invalidated = true;
                            attributes.clear();
                            yield null;
                        }
                        case "getId" -> id;
                        case "hashCode" -> System.identityHashCode(p);
                        case "equals" -> p == a[0];
                        default -> defaultValue(m.getReturnType());
                    });
        }
    }

    /** Builder-style request description. */
    public static final class Request {
        public String method = "GET";
        public String contextPath = "/urbansync";
        public String servletPath = "";
        public String pathInfo;
        public String body;
        public String contentType;
        public Session session;
        public final Map<String, String> headers = new HashMap<>();
        public final Map<String, String[]> params = new LinkedHashMap<>();
        public final Map<String, Object> attributes = new HashMap<>();

        public static Request of(String method, String servletPath, String pathInfo) {
            Request r = new Request();
            r.method = method;
            r.servletPath = servletPath;
            r.pathInfo = pathInfo;
            return r;
        }

        public Request json(String json) {
            this.body = json;
            this.contentType = "application/json";
            return this;
        }

        public Request with(Session s) {
            this.session = s;
            return this;
        }

        public Request param(String k, String v) {
            params.put(k, new String[]{v});
            return this;
        }

        public Request header(String k, String v) {
            headers.put(k, v);
            return this;
        }

        public String uri() {
            return contextPath + servletPath + (pathInfo == null ? "" : pathInfo);
        }

        public HttpServletRequest proxy() {
            return (HttpServletRequest) Proxy.newProxyInstance(FakeHttp.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class}, (p, m, a) -> switch (m.getName()) {
                        case "getMethod" -> method;
                        case "getContextPath" -> contextPath;
                        case "getServletPath" -> servletPath;
                        case "getPathInfo" -> pathInfo;
                        case "getRequestURI" -> uri();
                        case "getHeader" -> headers.get((String) a[0]);
                        case "getParameterMap" -> Collections.unmodifiableMap(params);
                        case "getContentType" -> contentType;
                        case "getContentLength" -> body == null ? -1 : body.length();
                        case "getReader" -> new BufferedReader(new StringReader(body == null ? "" : body));
                        case "getAttribute" -> attributes.get((String) a[0]);
                        case "getSession" -> {
                            boolean create = a == null || a.length == 0 || (Boolean) a[0];
                            if (session == null && create) {
                                session = new Session();
                            }
                            yield session == null ? null : session.proxy();
                        }
                        case "changeSessionId" -> {
                            session.id = session.id + "x";
                            yield session.id;
                        }
                        case "getScheme" -> "http";
                        case "getServerName" -> "localhost";
                        case "getServerPort" -> 8080;
                        case "getRemoteAddr" -> "127.0.0.1";
                        case "isSecure" -> false;
                        case "hashCode" -> System.identityHashCode(p);
                        case "equals" -> p == a[0];
                        default -> defaultValue(m.getReturnType());
                    });
        }
    }

    /** Records what a servlet or filter wrote. */
    public static final class Response {
        public int status = 200;
        public final Map<String, String> headers = new HashMap<>();
        public String contentType;
        public String redirect;
        public Integer sentError;
        private StringWriter buffer = new StringWriter();
        private PrintWriter writer = new PrintWriter(buffer);

        public String body() {
            writer.flush();
            return buffer.toString();
        }

        public HttpServletResponse proxy() {
            return (HttpServletResponse) Proxy.newProxyInstance(FakeHttp.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class}, (p, m, a) -> switch (m.getName()) {
                        case "setStatus" -> {
                            status = (Integer) a[0];
                            yield null;
                        }
                        case "getStatus" -> status;
                        case "setHeader" -> {
                            headers.put((String) a[0], (String) a[1]);
                            yield null;
                        }
                        case "getHeader" -> headers.get((String) a[0]);
                        case "setContentType" -> {
                            contentType = (String) a[0];
                            yield null;
                        }
                        case "getWriter" -> writer;
                        case "isCommitted" -> false;
                        case "resetBuffer" -> {
                            buffer = new StringWriter();
                            writer = new PrintWriter(buffer);
                            yield null;
                        }
                        case "sendRedirect" -> {
                            redirect = (String) a[0];
                            status = 302;
                            yield null;
                        }
                        case "sendError" -> {
                            sentError = (Integer) a[0];
                            status = sentError;
                            yield null;
                        }
                        case "hashCode" -> System.identityHashCode(p);
                        case "equals" -> p == a[0];
                        default -> defaultValue(m.getReturnType());
                    });
        }
    }

    /** A filter chain that records whether it was invoked. */
    public static final class Chain {
        public final AtomicBoolean called = new AtomicBoolean();

        public FilterChain proxy() {
            return (req, resp) -> called.set(true);
        }
    }

    public static ServletContext context(Map<String, Object> attributes) {
        return (ServletContext) Proxy.newProxyInstance(FakeHttp.class.getClassLoader(), new Class<?>[]{ServletContext.class},
                (p, m, a) -> switch (m.getName()) {
                    case "getAttribute" -> attributes.get((String) a[0]);
                    case "setAttribute" -> {
                        attributes.put((String) a[0], a[1]);
                        yield null;
                    }
                    case "getContextPath" -> "/urbansync";
                    case "hashCode" -> System.identityHashCode(p);
                    case "equals" -> p == a[0];
                    default -> defaultValue(m.getReturnType());
                });
    }

    public static ServletConfig servletConfig(ServletContext ctx) {
        return (ServletConfig) Proxy.newProxyInstance(FakeHttp.class.getClassLoader(), new Class<?>[]{ServletConfig.class},
                (p, m, a) -> switch (m.getName()) {
                    case "getServletContext" -> ctx;
                    case "getServletName" -> "test";
                    case "getInitParameterNames" -> Collections.emptyEnumeration();
                    default -> defaultValue(m.getReturnType());
                });
    }

    public static jakarta.servlet.FilterConfig filterConfig(ServletContext ctx) {
        return (jakarta.servlet.FilterConfig) Proxy.newProxyInstance(FakeHttp.class.getClassLoader(),
                new Class<?>[]{jakarta.servlet.FilterConfig.class}, (p, m, a) -> switch (m.getName()) {
                    case "getServletContext" -> ctx;
                    case "getFilterName" -> "test";
                    case "getInitParameterNames" -> Collections.emptyEnumeration();
                    default -> defaultValue(m.getReturnType());
                });
    }

    static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class || type == long.class || type == short.class || type == byte.class) {
            return type == long.class ? 0L : 0;
        }
        if (type == double.class || type == float.class) {
            return 0.0;
        }
        return null;
    }
}
