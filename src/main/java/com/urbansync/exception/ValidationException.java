package com.urbansync.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Invalid user input. Carries per-field messages so forms can highlight each field. */
public class ValidationException extends UrbanSyncException {

    private final Map<String, String> fieldErrors;

    public ValidationException(String message) {
        this(message, Map.of());
    }

    public ValidationException(String message, Map<String, String> fieldErrors) {
        super(message);
        this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }

    /** Convenience constructor for a single invalid field. */
    public static ValidationException forField(String field, String message) {
        return new ValidationException(message, Map.of(field, message));
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }

    @Override
    public int httpStatus() {
        return 400;
    }

    @Override
    public String errorCode() {
        return "VALIDATION_FAILED";
    }
}
