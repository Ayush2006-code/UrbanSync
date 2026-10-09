package com.urbansync.exception;

/** The authenticated user lacks the permission required for the operation. */
public class AccessDeniedException extends UrbanSyncException {
    public AccessDeniedException(String message) { super(message); }
    public AccessDeniedException(String message, Throwable cause) { super(message, cause); }
    @Override public int httpStatus() { return 403; }
    @Override public String errorCode() { return "FORBIDDEN"; }
}
