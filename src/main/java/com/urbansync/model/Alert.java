package com.urbansync.model;

import java.time.Instant;
import java.util.Map;

/** A city alert. {@code read} is the per-viewer read state, filled in when listing. */
public class Alert extends BaseEntity {

    private String title;
    private String message;
    private AlertEnums.Severity severity;
    private AlertEnums.Audience audience;
    private Long zoneId;
    private String zoneName;
    private AlertEnums.Source sourceType = AlertEnums.Source.MANUAL;
    private Long sourceId;
    private boolean active = true;
    private Instant expiresAt;
    private boolean read;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public AlertEnums.Severity getSeverity() {
        return severity;
    }

    public void setSeverity(AlertEnums.Severity severity) {
        this.severity = severity;
    }

    public AlertEnums.Audience getAudience() {
        return audience;
    }

    public void setAudience(AlertEnums.Audience audience) {
        this.audience = audience;
    }

    public Long getZoneId() {
        return zoneId;
    }

    public void setZoneId(Long zoneId) {
        this.zoneId = zoneId;
    }

    public String getZoneName() {
        return zoneName;
    }

    public void setZoneName(String zoneName) {
        this.zoneName = zoneName;
    }

    public AlertEnums.Source getSourceType() {
        return sourceType;
    }

    public void setSourceType(AlertEnums.Source sourceType) {
        this.sourceType = sourceType;
    }

    public Long getSourceId() {
        return sourceId;
    }

    public void setSourceId(Long sourceId) {
        this.sourceId = sourceId;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = super.toJson();
        json.put("title", title);
        json.put("message", message);
        json.put("severity", severity);
        json.put("audience", audience);
        json.put("zoneId", zoneId);
        json.put("zoneName", zoneName);
        json.put("sourceType", sourceType);
        json.put("sourceId", sourceId);
        json.put("active", active);
        json.put("expiresAt", expiresAt);
        json.put("read", read);
        return json;
    }
}
