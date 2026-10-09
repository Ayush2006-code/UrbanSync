package com.urbansync.dto;

import com.urbansync.util.JsonSerializable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** One page of results plus the total count (generic over the item type). */
public record PageResult<T>(List<T> items, long total, int page, int size) implements JsonSerializable {

    public PageResult {
        items = List.copyOf(items);
    }

    public int totalPages() {
        return size == 0 ? 0 : (int) ((total + size - 1) / size);
    }

    /** Transforms the items while keeping paging information. */
    public <R> PageResult<R> map(Function<T, R> mapper) {
        return new PageResult<>(items.stream().map(mapper).toList(), total, page, size);
    }

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("items", items);
        json.put("total", total);
        json.put("page", page);
        json.put("size", size);
        json.put("totalPages", totalPages());
        return json;
    }
}
