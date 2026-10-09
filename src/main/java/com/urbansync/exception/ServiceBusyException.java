package com.urbansync.exception;

/** A bounded worker pool is saturated; the caller may retry later. */
public class ServiceBusyException extends UrbanSyncException {
    public ServiceBusyException(String message) { super(message); }
    public ServiceBusyException(String message, Throwable cause) { super(message, cause); }
    @Override public int httpStatus() { return 503; }
    @Override public String errorCode() { return "SERVICE_BUSY"; }
}
