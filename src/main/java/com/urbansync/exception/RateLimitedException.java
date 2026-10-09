package com.urbansync.exception;

/** Too many failed attempts; the caller must wait before retrying. */
public class RateLimitedException extends UrbanSyncException {
    public RateLimitedException(String message) { super(message); }
    public RateLimitedException(String message, Throwable cause) { super(message, cause); }
    @Override public int httpStatus() { return 429; }
    @Override public String errorCode() { return "TOO_MANY_ATTEMPTS"; }
}
