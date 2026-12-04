package com.urbansync.filter;

import com.urbansync.security.RequestContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * First filter for every request: sets browser security headers and the per-request
 * audit context (client IP), which is always cleared afterwards.
 *
 * <p>The Content-Security-Policy allows scripts and styles only from this application
 * (no inline scripts, no third-party hosts), which blocks most XSS payloads even if one
 * slipped past output encoding.</p>
 */
public class SecurityHeadersFilter extends HttpFilter {

    static final String CSP = "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
            + "img-src 'self' data:; font-src 'self'; connect-src 'self'; object-src 'none'; "
            + "frame-ancestors 'none'; base-uri 'self'; form-action 'self'";

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        resp.setHeader("Content-Security-Policy", CSP);
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("X-Frame-Options", "DENY");
        resp.setHeader("Referrer-Policy", "same-origin");
        resp.setHeader("Permissions-Policy", "geolocation=(), camera=(), microphone=()");
        if (req.isSecure()) {
            resp.setHeader("Strict-Transport-Security", "max-age=31536000");
        }
        RequestContext.set(req.getRemoteAddr());
        try {
            chain.doFilter(req, resp);
        } finally {
            RequestContext.clear();
        }
    }
}
