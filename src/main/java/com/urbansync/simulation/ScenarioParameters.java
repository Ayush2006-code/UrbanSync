package com.urbansync.simulation;

import com.urbansync.exception.ValidationException;
import com.urbansync.util.Validator;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Validated, immutable scenario parameters (all values are whole numbers or ids). */
public final class ScenarioParameters {

    private final Map<String, Long> values;

    private ScenarioParameters(Map<String, Long> values) {
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    /**
     * Validates raw input against the specs: required values, numeric ranges, and that
     * referenced zones/roads exist in the snapshot. Missing optional integers take their defaults.
     */
    public static ScenarioParameters parse(Map<String, ?> raw, List<ParameterSpec> specs, CitySnapshot snapshot) {
        Map<String, ?> input = raw == null ? Map.of() : raw;
        Validator v = new Validator();
        Map<String, Long> values = new LinkedHashMap<>();
        for (ParameterSpec spec : specs) {
            Object value = input.get(spec.name());
            Long number = toLong(value);
            if (value != null && !(value instanceof String s && s.isBlank()) && number == null) {
                v.add(spec.name(), spec.label() + " must be a whole number.");
                continue;
            }
            if (number == null) {
                if (spec.defaultValue() != null) {
                    values.put(spec.name(), spec.defaultValue().longValue());
                } else if (spec.required()) {
                    v.add(spec.name(), spec.label() + " is required.");
                }
                continue;
            }
            switch (spec.kind()) {
                case INTEGER -> {
                    if (number < spec.min() || number > spec.max()) {
                        v.add(spec.name(), spec.label() + " must be between " + spec.min() + " and " + spec.max() + ".");
                        continue;
                    }
                }
                case ZONE -> {
                    if (snapshot.zone(number).isEmpty()) {
                        v.add(spec.name(), "Select a valid zone.");
                        continue;
                    }
                }
                case ROAD -> {
                    if (snapshot.road(number).isEmpty()) {
                        v.add(spec.name(), "Select a valid road.");
                        continue;
                    }
                }
            }
            values.put(spec.name(), number);
        }
        v.throwIfInvalid();
        return new ScenarioParameters(values);
    }

    private static Long toLong(Object value) {
        if (value instanceof Long l) {
            return l;
        }
        if (value instanceof Integer i) {
            return i.longValue();
        }
        if (value instanceof Double d && d == Math.rint(d)) {
            return d.longValue();
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    public boolean has(String name) {
        return values.containsKey(name);
    }

    public long getLong(String name) {
        Long value = values.get(name);
        if (value == null) {
            throw new ValidationException("Missing parameter: " + name);
        }
        return value;
    }

    public int getInt(String name) {
        return (int) getLong(name);
    }

    public Long optionalLong(String name) {
        return values.get(name);
    }

    public Map<String, Long> asMap() {
        return values;
    }

    /** Returns a copy with one value replaced (used by sweeps to vary the target). */
    public static Map<String, Object> with(Map<String, ?> raw, String name, Object value) {
        Map<String, Object> copy = new LinkedHashMap<>(raw == null ? Map.of() : raw);
        copy.put(name, value);
        return copy;
    }
}
