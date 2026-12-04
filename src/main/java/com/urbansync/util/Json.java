package com.urbansync.util;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;

/**
 * Minimal, dependency-free JSON writer.
 *
 * <p>Supported values: {@code null}, {@link String}, {@link Number}, {@link Boolean},
 * {@link Enum} (written as its name), {@link Instant} and {@link LocalDate} (ISO-8601),
 * {@link Map}, {@link Collection}, arrays of objects, {@link JsonSerializable} and Java
 * records. Everything else is rejected so that no object is ever serialised by accident.</p>
 */
public final class Json {

    private static final int MAX_DEPTH = 64;

    private Json() {
    }

    public static String stringify(Object value) {
        StringBuilder out = new StringBuilder(256);
        write(out, value, 0);
        return out.toString();
    }

    private static void write(StringBuilder out, Object value, int depth) {
        if (depth > MAX_DEPTH) {
            throw new IllegalArgumentException("JSON nesting too deep");
        }
        if (value == null) {
            out.append("null");
        } else if (value instanceof String s) {
            writeString(out, s);
        } else if (value instanceof Double d) {
            writeDouble(out, d);
        } else if (value instanceof Float f) {
            writeDouble(out, f.doubleValue());
        } else if (value instanceof Number n) {
            out.append(n);
        } else if (value instanceof Boolean b) {
            out.append(b);
        } else if (value instanceof Enum<?> e) {
            writeString(out, e.name());
        } else if (value instanceof Instant || value instanceof LocalDate) {
            writeString(out, value.toString());
        } else if (value instanceof JsonSerializable js) {
            write(out, js.toJson(), depth + 1);
        } else if (value instanceof Map<?, ?> map) {
            writeMap(out, map, depth);
        } else if (value instanceof Collection<?> c) {
            writeArray(out, c.toArray(), depth);
        } else if (value instanceof Object[] array) {
            writeArray(out, array, depth);
        } else if (value.getClass().isRecord()) {
            writeRecord(out, value, depth);
        } else {
            throw new IllegalArgumentException("Type not JSON-serialisable: " + value.getClass().getName());
        }
    }

    private static void writeDouble(StringBuilder out, double d) {
        if (Double.isNaN(d) || Double.isInfinite(d)) {
            out.append("null");
        } else if (d == Math.rint(d) && Math.abs(d) < 1e15) {
            out.append((long) d);
        } else {
            out.append(d);
        }
    }

    private static void writeMap(StringBuilder out, Map<?, ?> map, int depth) {
        out.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!first) {
                out.append(',');
            }
            first = false;
            writeString(out, String.valueOf(entry.getKey()));
            out.append(':');
            write(out, entry.getValue(), depth + 1);
        }
        out.append('}');
    }

    private static void writeArray(StringBuilder out, Object[] values, int depth) {
        out.append('[');
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                out.append(',');
            }
            write(out, values[i], depth + 1);
        }
        out.append(']');
    }

    private static void writeRecord(StringBuilder out, Object record, int depth) {
        out.append('{');
        RecordComponent[] components = record.getClass().getRecordComponents();
        for (int i = 0; i < components.length; i++) {
            if (i > 0) {
                out.append(',');
            }
            writeString(out, components[i].getName());
            out.append(':');
            try {
                write(out, components[i].getAccessor().invoke(record), depth + 1);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot read record component " + components[i].getName(), e);
            }
        }
        out.append('}');
    }

    /** Writes a JSON string literal, escaping quotes, control characters and HTML-sensitive characters. */
    static void writeString(StringBuilder out, String s) {
        out.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                // Escaping < > & keeps JSON safe even if it is ever embedded in HTML.
                case '<' -> out.append("\\u003c");
                case '>' -> out.append("\\u003e");
                case '&' -> out.append("\\u0026");
                case ' ' -> out.append("\\u2028");
                case ' ' -> out.append("\\u2029");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }
}
