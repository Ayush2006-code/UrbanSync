package com.urbansync.exception;

/** The operation conflicts with the current state (e.g. a resource that is already assigned). */
public class ConflictException extends UrbanSyncException {
    public ConflictException(String message) { super(message); }
    public ConflictException(String message, Throwable cause) { super(message, cause); }
    @Override public int httpStatus() { return 409; }
    @Override public String errorCode() { return "CONFLICT"; }
}
