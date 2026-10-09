package com.urbansync.util;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Typed, validating access to user input — either a parsed JSON body or HTTP query
 * parameters. Each accessor records a field error in the shared {@link Validator}
 * instead of throwing, so callers can validate a whole form and then call
 * {@link #validate()} once.
 */
public final class Input {

    private final Map<String, Object> values;
    private final Validator validator = new Validator();

    private Input(Map<String, Object> values) {
        this.values = values;
    }

    /** Wraps a parsed JSON object. */
    public static Input of(Map<String, Object> json) {
        return new Input(json == null ? Map.of() : Collections.unmodifiableMap(json));
    }

    /** Wraps query parameters ({@code request.getParameterMap()}); only the first value of each is used. */
    public static Input ofParams(Map<String, String[]> params) {
        Map<String, Object> flat = new LinkedHashMap<>();
        if (params != null) {
            params.forEach((k, v) -> {
                if (v != null && v.length > 0) {
                    flat.put(k, v[0]);
                }
            });
        }
        return new Input(flat);
    }

    public Validator validator() {
        return validator;
    }

    /** Throws a ValidationException if any accessor recorded an error. */
    public void validate() {
        validator.throwIfInvalid();
    }

    public boolean has(String field) {
        Object v = values.get(field);
        return v != null && !(v instanceof String s && s.isBlank());
    }

    /** Trimmed text; null when absent or blank. */
    public String text(String field, String label, boolean required, int maxLength) {
        Object raw = values.get(field);
        if (raw == null || (raw instanceof String s && s.isBlank())) {
            if (required) {
                validator.add(field, label + " is required.");
            }
            return null;
        }
        if (!(raw instanceof String)) {
            validator.add(field, label + " must be text.");
            return null;
        }
        String value = ((String) raw).trim();
        if (value.length() > maxLength) {
            validator.add(field, label + " must be at most " + maxLength + " characters.");
            return null;
        }
        return value;
    }

    /** Raw (untrimmed) secret such as a password; never logged. */
    public String secret(String field, String label, boolean required) {
        Object raw = values.get(field);
        if (raw == null || (raw instanceof String s && s.isEmpty())) {
            if (required) {
                validator.add(field, label + " is required.");
            }
            return null;
        }
        if (!(raw instanceof String s)) {
            validator.add(field, label + " must be text.");
            return null;
        }
        if (s.length() > 200) {
            validator.add(field, label + " is too long.");
            return null;
        }
        return s;
    }

    public String email(String field, String label, boolean required) {
        String value = text(field, label, required, 190);
        if (value == null) {
            return null;
        }
        value = value.toLowerCase(Locale.ROOT);
        if (!Validator.isEmail(value)) {
            validator.add(field, "Enter a valid email address.");
            return null;
        }
        return value;
    }

    public Long id(String field, String label, boolean required) {
        Long value = longValue(field, label, required);
        if (value != null && value <= 0) {
            validator.add(field, label + " is invalid.");
            return null;
        }
        return value;
    }

    public Integer integer(String field, String label, boolean required, int min, int max) {
        Long value = longValue(field, label, required);
        if (value == null) {
            return null;
        }
        if (value < min || value > max) {
            validator.add(field, label + " must be between " + min + " and " + max + ".");
            return null;
        }
        return value.intValue();
    }

    public Double decimal(String field, String label, boolean required, double min, double max) {
        Object raw = values.get(field);
        if (raw == null || (raw instanceof String s && s.isBlank())) {
            if (required) {
                validator.add(field, label + " is required.");
            }
            return null;
        }
        double value;
        if (raw instanceof Number n) {
            value = n.doubleValue();
        } else if (raw instanceof String s) {
            try {
                value = Double.parseDouble(s.trim());
            } catch (NumberFormatException e) {
                validator.add(field, label + " must be a number.");
                return null;
            }
        } else {
            validator.add(field, label + " must be a number.");
            return null;
        }
        if (Double.isNaN(value) || value < min || value > max) {
            validator.add(field, label + " must be between " + min + " and " + max + ".");
            return null;
        }
        return value;
    }

    public Boolean bool(String field, String label, boolean required) {
        Object raw = values.get(field);
        if (raw == null || (raw instanceof String s && s.isBlank())) {
            if (required) {
                validator.add(field, label + " is required.");
            }
            return null;
        }
        if (raw instanceof Boolean b) {
            return b;
        }
        if (raw instanceof String s) {
            if ("true".equalsIgnoreCase(s.trim())) {
                return true;
            }
            if ("false".equalsIgnoreCase(s.trim())) {
                return false;
            }
        }
        validator.add(field, label + " must be true or false.");
        return null;
    }

    public <E extends Enum<E>> E enumValue(String field, String label, Class<E> type, boolean required) {
        Object raw = values.get(field);
        if (raw == null || (raw instanceof String s && s.isBlank())) {
            if (required) {
                validator.add(field, label + " is required.");
            }
            return null;
        }
        if (raw instanceof String s) {
            try {
                return Enum.valueOf(type, s.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                // fall through to the error below
            }
        }
        validator.add(field, label + " has an invalid value.");
        return null;
    }

    private Long longValue(String field, String label, boolean required) {
        Object raw = values.get(field);
        if (raw == null || (raw instanceof String s && s.isBlank())) {
            if (required) {
                validator.add(field, label + " is required.");
            }
            return null;
        }
        if (raw instanceof Long l) {
            return l;
        }
        if (raw instanceof Integer i) {
            return i.longValue();
        }
        if (raw instanceof Double d && d == Math.rint(d) && Math.abs(d) < 9.0e15) {
            return d.longValue();
        }
        if (raw instanceof String s) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException e) {
                validator.add(field, label + " must be a whole number.");
                return null;
            }
        }
        validator.add(field, label + " must be a whole number.");
        return null;
    }
}
