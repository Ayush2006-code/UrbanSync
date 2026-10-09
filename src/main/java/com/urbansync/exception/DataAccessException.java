package com.urbansync.exception;

/**
 * Wraps a {@link java.sql.SQLException}. The user-facing message is deliberately generic;
 * the SQL error is preserved as the cause and logged on the server only.
 */
public class DataAccessException extends UrbanSyncException {

    public static final String USER_MESSAGE =
            "A database error occurred. The change was not saved. Please try again.";

    public DataAccessException(Throwable cause) {
        super(USER_MESSAGE, cause);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public int httpStatus() {
        return 500;
    }

    @Override
    public String errorCode() {
        return "DATABASE_ERROR";
    }
}
