package com.urbansync.model;

import java.time.Instant;
import java.util.Map;

/** A city incident (fire, accident, outage ...) managed by city staff. */
public class Incident extends BaseEntity {

    private String referenceCode;
    private String title;
    private String description;
    private IncidentCategory category;
    private Severity severity;
    private int urgency;
    private int affectedPeople;
    private IncidentStatus status = IncidentStatus.REPORTED;
    private long zoneId;
    private String zoneName;
    private Long roadId;
    private String roadName;
    private String locationNote;
    private Long reportedById;
    private String reportedByName;
    private Instant updatedAt;
    private Instant resolvedAt;
    private int activeAssignments;

    public String getReferenceCode() {
        return referenceCode;
    }

    public void setReferenceCode(String referenceCode) {
        this.referenceCode = referenceCode;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public IncidentCategory getCategory() {
        return category;
    }

    public void setCategory(IncidentCategory category) {
        this.category = category;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public int getUrgency() {
        return urgency;
    }

    public void setUrgency(int urgency) {
        this.urgency = urgency;
    }

    public int getAffectedPeople() {
        return affectedPeople;
    }

    public void setAffectedPeople(int affectedPeople) {
        this.affectedPeople = affectedPeople;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setStatus(IncidentStatus status) {
        this.status = status;
    }

    public long getZoneId() {
        return zoneId;
    }

    public void setZoneId(long zoneId) {
        this.zoneId = zoneId;
    }

    public String getZoneName() {
        return zoneName;
    }

    public void setZoneName(String zoneName) {
        this.zoneName = zoneName;
    }

    public Long getRoadId() {
        return roadId;
    }

    public void setRoadId(Long roadId) {
        this.roadId = roadId;
    }

    public String getRoadName() {
        return roadName;
    }

    public void setRoadName(String roadName) {
        this.roadName = roadName;
    }

    public String getLocationNote() {
        return locationNote;
    }

    public void setLocationNote(String locationNote) {
        this.locationNote = locationNote;
    }

    public Long getReportedById() {
        return reportedById;
    }

    public void setReportedById(Long reportedById) {
        this.reportedById = reportedById;
    }

    public String getReportedByName() {
        return reportedByName;
    }

    public void setReportedByName(String reportedByName) {
        this.reportedByName = reportedByName;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(Instant resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public int getActiveAssignments() {
        return activeAssignments;
    }

    public void setActiveAssignments(int activeAssignments) {
        this.activeAssignments = activeAssignments;
    }

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = super.toJson();
        json.put("referenceCode", referenceCode);
        json.put("title", title);
        json.put("description", description);
        json.put("category", category);
        json.put("severity", severity);
        json.put("urgency", urgency);
        json.put("affectedPeople", affectedPeople);
        json.put("status", status);
        json.put("active", status != null && status.isActive());
        json.put("zoneId", zoneId);
        json.put("zoneName", zoneName);
        json.put("roadId", roadId);
        json.put("roadName", roadName);
        json.put("locationNote", locationNote);
        json.put("reportedByName", reportedByName);
        json.put("updatedAt", updatedAt);
        json.put("resolvedAt", resolvedAt);
        json.put("activeAssignments", activeAssignments);
        json.put("allowedNextStatuses", status == null ? null : status.allowedNext());
        return json;
    }
}
