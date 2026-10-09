package com.urbansync.model;

import java.time.Instant;
import java.util.Map;

/** A deployable city resource (ambulance, fire engine, police unit, utility team ...). */
public class Resource extends BaseEntity {

    private String code;
    private String name;
    private ResourceType resourceType;
    private ResourceStatus status = ResourceStatus.AVAILABLE;
    private long homeZoneId;
    private String homeZoneName;
    private int crewSize;
    private Instant lastMaintenanceAt;
    private String notes;
    private Instant updatedAt;
    private Long currentIncidentId;
    private String currentIncidentRef;
    private Long currentIncidentZoneId;

    public boolean isAvailable() {
        return status == ResourceStatus.AVAILABLE;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ResourceType getResourceType() {
        return resourceType;
    }

    public void setResourceType(ResourceType resourceType) {
        this.resourceType = resourceType;
    }

    public ResourceStatus getStatus() {
        return status;
    }

    public void setStatus(ResourceStatus status) {
        this.status = status;
    }

    public long getHomeZoneId() {
        return homeZoneId;
    }

    public void setHomeZoneId(long homeZoneId) {
        this.homeZoneId = homeZoneId;
    }

    public String getHomeZoneName() {
        return homeZoneName;
    }

    public void setHomeZoneName(String homeZoneName) {
        this.homeZoneName = homeZoneName;
    }

    public int getCrewSize() {
        return crewSize;
    }

    public void setCrewSize(int crewSize) {
        this.crewSize = crewSize;
    }

    public Instant getLastMaintenanceAt() {
        return lastMaintenanceAt;
    }

    public void setLastMaintenanceAt(Instant lastMaintenanceAt) {
        this.lastMaintenanceAt = lastMaintenanceAt;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Long getCurrentIncidentId() {
        return currentIncidentId;
    }

    public void setCurrentIncidentId(Long currentIncidentId) {
        this.currentIncidentId = currentIncidentId;
    }

    public String getCurrentIncidentRef() {
        return currentIncidentRef;
    }

    public void setCurrentIncidentRef(String currentIncidentRef) {
        this.currentIncidentRef = currentIncidentRef;
    }

    public Long getCurrentIncidentZoneId() {
        return currentIncidentZoneId;
    }

    public void setCurrentIncidentZoneId(Long currentIncidentZoneId) {
        this.currentIncidentZoneId = currentIncidentZoneId;
    }

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = super.toJson();
        json.put("code", code);
        json.put("name", name);
        json.put("resourceType", resourceType);
        json.put("resourceTypeLabel", resourceType == null ? null : resourceType.label());
        json.put("status", status);
        json.put("homeZoneId", homeZoneId);
        json.put("homeZoneName", homeZoneName);
        json.put("crewSize", crewSize);
        json.put("lastMaintenanceAt", lastMaintenanceAt);
        json.put("notes", notes);
        json.put("updatedAt", updatedAt);
        json.put("currentIncidentId", currentIncidentId);
        json.put("currentIncidentRef", currentIncidentRef);
        json.put("currentIncidentZoneId", currentIncidentZoneId);
        return json;
    }
}
