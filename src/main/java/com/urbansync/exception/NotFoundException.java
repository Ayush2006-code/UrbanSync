package com.urbansync.exception;

/** The requested record does not exist or is not visible to the current user. */
public class NotFoundException extends UrbanSyncException {
    public NotFoundException(String message) { super(message); }
    public NotFoundException(String message, Throwable cause) { super(message, cause); }
    @Override public int httpStatus() { return 404; }
    @Override public String errorCode() { return "NOT_FOUND"; }
}
