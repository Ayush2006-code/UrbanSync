package com.urbansync.dto;

import com.urbansync.util.Input;

/**
 * Validated paging and sorting request. {@code sort} is a logical key that each DAO maps
 * to a whitelisted column, so a user-supplied value can never reach the SQL text.
 */
public record PageRequest(int page, int size, String sort, boolean ascending) {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    public PageRequest {
        page = Math.max(1, page);
        size = Math.min(MAX_SIZE, Math.max(1, size));
    }

    public static PageRequest of(int page, int size) {
        return new PageRequest(page, size, null, false);
    }

    /** Reads {@code page}, {@code size}, {@code sort} and {@code dir} from input. */
    public static PageRequest from(Input in) {
        Integer page = in.integer("page", "Page", false, 1, 100_000);
        Integer size = in.integer("size", "Page size", false, 1, MAX_SIZE);
        String sort = in.text("sort", "Sort", false, 40);
        String dir = in.text("dir", "Sort direction", false, 4);
        return new PageRequest(page == null ? 1 : page, size == null ? DEFAULT_SIZE : size, sort,
                "asc".equalsIgnoreCase(dir));
    }

    public int offset() {
        return (page - 1) * size;
    }
}
