package com.urbansync.model;

import java.time.Instant;
import java.util.Map;

/** A citizen complaint. Residents may only ever see complaints they submitted. */
public class Complaint extends BaseEntity {

    private String referenceCode;
    private long residentId;
    private String residentName;
    private ComplaintEnums.Category category;
    private String title;
    private String description;
    private long zoneId;
    private String zoneName;
    private String locationNote;
    private ComplaintEnums.Priority priority = ComplaintEnums.Priority.MEDIUM;
    private ComplaintEnums.Status status = ComplaintEnums.Status.SUBMITTED;
    private String resolutionNote;
    private Long linkedIncidentId;
    private String linkedIncidentRef;
    private Instant updatedAt;
    private Instant resolvedAt;

    /** True when the given user submitted this complaint. */
    public boolean isOwnedBy(long userId) {
        return residentId == userId;
    }

    public String getReferenceCode() {
        return referenceCode;
    }

    public void setReferenceCode(String referenceCode) {
        this.referenceCode = referenceCode;
    }

    public long getResidentId() {
        return residentId;
    }

    public void setResidentId(long residentId) {
        this.residentId = residentId;
    }

    public String getResidentName() {
        return residentName;
    }

    public void setResidentName(String residentName) {
        this.residentName = residentName;
    }

    public ComplaintEnums.Category getCategory() {
        return category;
    }

    public void setCategory(ComplaintEnums.Category category) {
        this.category = category;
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

    public String getLocationNote() {
        return locationNote;
    }

    public void setLocationNote(String locationNote) {
        this.locationNote = locationNote;
    }

    public ComplaintEnums.Priority getPriority() {
        return priority;
    }

    public void setPriority(ComplaintEnums.Priority priority) {
        this.priority = priority;
    }

    public ComplaintEnums.Status getStatus() {
        return status;
    }

    public void setStatus(ComplaintEnums.Status status) {
        this.status = status;
    }

    public String getResolutionNote() {
        return resolutionNote;
    }

    public void setResolutionNote(String resolutionNote) {
        this.resolutionNote = resolutionNote;
    }

    public Long getLinkedIncidentId() {
        return linkedIncidentId;
    }

    public void setLinkedIncidentId(Long linkedIncidentId) {
        this.linkedIncidentId = linkedIncidentId;
    }

    public String getLinkedIncidentRef() {
        return linkedIncidentRef;
    }

    public void setLinkedIncidentRef(String linkedIncidentRef) {
        this.linkedIncidentRef = linkedIncidentRef;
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

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = super.toJson();
        json.put("referenceCode", referenceCode);
        json.put("residentId", residentId);
        json.put("residentName", residentName);
        json.put("category", category);
        json.put("title", title);
        json.put("description", description);
        json.put("zoneId", zoneId);
        json.put("zoneName", zoneName);
        json.put("locationNote", locationNote);
        json.put("priority", priority);
        json.put("status", status);
        json.put("open", status != null && status.isOpen());
        json.put("resolutionNote", resolutionNote);
        json.put("linkedIncidentId", linkedIncidentId);
        json.put("linkedIncidentRef", linkedIncidentRef);
        json.put("updatedAt", updatedAt);
        json.put("resolvedAt", resolvedAt);
        return json;
    }
}
