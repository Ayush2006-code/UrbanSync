package com.urbansync.exception;

/**
 * The application cannot start because required configuration (for example the
 * database URL) is missing or invalid. The message names the missing settings but
 * never contains secret values.
 */
public class ConfigurationException extends UrbanSyncException {

    public ConfigurationException(String message) {
        super(message);
    }

    public ConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public int httpStatus() {
        return 503;
    }

    @Override
    public String errorCode() {
        return "CONFIGURATION_ERROR";
    }
}
