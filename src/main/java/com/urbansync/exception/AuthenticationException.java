package com.urbansync.exception;

/** Login failed or no authenticated session exists. */
public class AuthenticationException extends UrbanSyncException {
    public AuthenticationException(String message) { super(message); }
    public AuthenticationException(String message, Throwable cause) { super(message, cause); }
    @Override public int httpStatus() { return 401; }
    @Override public String errorCode() { return "UNAUTHENTICATED"; }
}
