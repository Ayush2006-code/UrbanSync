package com.urbansync.security;

/**
 * Per-request data that services need for auditing (the client IP), held in a
 * {@link ThreadLocal}. A filter sets it at the start of each request and always clears
 * it in a {@code finally} block so pooled Tomcat threads never leak values between requests.
 */
public final class RequestContext {

    private static final ThreadLocal<String> CLIENT_IP = new ThreadLocal<>();

    private RequestContext() {
    }

    public static void set(String clientIp) {
        CLIENT_IP.set(clientIp);
    }

    public static String clientIp() {
        return CLIENT_IP.get();
    }

    public static void clear() {
        CLIENT_IP.remove();
    }
}
