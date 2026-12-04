package com.urbansync.util;

import com.urbansync.exception.ValidationException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Collects field-level validation errors so a form can show every problem at once,
 * then throws a single {@link ValidationException}.
 */
public final class Validator {

    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9 ()-]{6,20}$");

    private final Map<String, String> errors = new LinkedHashMap<>();

    /** Records an error for a field; the first error per field is kept. */
    public Validator add(String field, String message) {
        errors.putIfAbsent(field, message);
        return this;
    }

    /** Records {@code message} for {@code field} when {@code condition} is false. */
    public Validator check(boolean condition, String field, String message) {
        if (!condition) {
            add(field, message);
        }
        return this;
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public boolean hasError(String field) {
        return errors.containsKey(field);
    }

    public Map<String, String> errors() {
        return Map.copyOf(errors);
    }

    /** Throws a {@link ValidationException} listing all collected errors, if any. */
    public void throwIfInvalid() {
        if (!errors.isEmpty()) {
            String message = errors.size() == 1
                    ? errors.values().iterator().next()
                    : "Please correct the highlighted fields.";
            throw new ValidationException(message, errors);
        }
    }

    public static boolean isEmail(String value) {
        return value != null && value.length() <= 190 && EMAIL.matcher(value).matches();
    }

    public static boolean isPhone(String value) {
        return value != null && PHONE.matcher(value).matches();
    }
}
