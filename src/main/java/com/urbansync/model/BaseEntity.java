package com.urbansync.model;

import com.urbansync.util.JsonSerializable;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Common state of persisted entities: a database identity and a creation time.
 *
 * <p>Subclasses add their own fields and extend {@link #toJson()} by calling
 * {@code super.toJson()} first, so the id/createdAt representation is defined once.</p>
 */
public abstract class BaseEntity implements JsonSerializable {

    private long id;
    private Instant createdAt;

    protected BaseEntity() {
    }

    protected BaseEntity(long id, Instant createdAt) {
        this.id = id;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    /** A new entity has no database identity yet. */
    public boolean isNew() {
        return id <= 0;
    }

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", id);
        json.put("createdAt", createdAt);
        return json;
    }
}
