package com.urbansync.exception;

/**
 * Root of the application's exception hierarchy.
 *
 * <p>Every subclass declares the HTTP status and a stable machine-readable error code,
 * so the web layer can translate any application failure into a consistent JSON error
 * without a chain of {@code instanceof} checks (polymorphism instead of branching).
 * The message of an {@code UrbanSyncException} is always safe to show to the user;
 * technical details are kept in the cause and only written to the server log.</p>
 */
public abstract class UrbanSyncException extends RuntimeException {

    protected UrbanSyncException(String message) {
        super(message);
    }

    protected UrbanSyncException(String message, Throwable cause) {
        super(message, cause);
    }

    /** HTTP status code the web layer should return. */
    public abstract int httpStatus();

    /** Stable error identifier used by the frontend. */
    public abstract String errorCode();
}
