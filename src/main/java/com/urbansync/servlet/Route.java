package com.urbansync.servlet;

import com.urbansync.exception.NotFoundException;

import java.util.ArrayList;
import java.util.List;

/**
 * Parsed {@code pathInfo} of a servlet request, e.g. {@code /12/status} → ["12", "status"].
 * Patterns use {@code {id}} for a positive numeric segment: {@code route.is("{id}", "status")}.
 */
public final class Route {

    private final List<String> segments;

    private Route(List<String> segments) {
        this.segments = segments;
    }

    public static Route of(String pathInfo) {
        List<String> parts = new ArrayList<>();
        if (pathInfo != null) {
            for (String part : pathInfo.split("/")) {
                if (!part.isEmpty()) {
                    parts.add(part);
                }
            }
        }
        return new Route(List.copyOf(parts));
    }

    public int size() {
        return segments.size();
    }

    public String segment(int index) {
        return segments.get(index);
    }

    public boolean is(String... pattern) {
        if (pattern.length != segments.size()) {
            return false;
        }
        for (int i = 0; i < pattern.length; i++) {
            String p = pattern[i];
            String s = segments.get(i);
            if ("{id}".equals(p)) {
                if (!s.matches("[1-9][0-9]{0,17}")) {
                    return false;
                }
            } else if ("{name}".equals(p)) {
                if (!s.matches("[A-Za-z0-9_.-]{1,60}")) {
                    return false;
                }
            } else if (!p.equals(s)) {
                return false;
            }
        }
        return true;
    }

    /** The numeric id at {@code index}; 404 when it is not a valid id. */
    public long id(int index) {
        try {
            long id = Long.parseLong(segments.get(index));
            if (id <= 0) {
                throw new NumberFormatException();
            }
            return id;
        } catch (RuntimeException e) {
            throw new NotFoundException("Not found.");
        }
    }

    @Override
    public String toString() {
        return "/" + String.join("/", segments);
    }
}
