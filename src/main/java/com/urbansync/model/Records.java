package com.urbansync.model;

import com.urbansync.util.JsonSerializable;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable read-model records (history entries, readings, log lines). They are
 * created from database rows and never modified, so Java records are a natural fit.
 */
public final class Records {

    private Records() {
    }

    /** One change in an incident's history. */
    public record IncidentHistoryEntry(long id, long incidentId, String actorName, String action,
                                       String fromValue, String toValue, String note, Instant createdAt) {
    }

    /**
     * One change in a complaint's history. Residents see {@code actorRole} ("City staff")
     * rather than staff names; see {@link #toResidentView()}.
     */
    public record ComplaintHistoryEntry(long id, long complaintId, String actorName, Role actorRole,
                                        String fromStatus, String toStatus, String note, Instant createdAt) {

        public ComplaintHistoryEntry toResidentView() {
            String label = actorRole == null ? "System"
                    : actorRole == Role.RESIDENT ? "You" : "City staff";
            return new ComplaintHistoryEntry(id, complaintId, label, actorRole, fromStatus, toStatus, note, createdAt);
        }
    }

    /** A resource-to-incident assignment (open when {@code releasedAt} is null). */
    public record Assignment(long id, long resourceId, String resourceCode, String resourceName,
                             ResourceType resourceType, long incidentId, String incidentRef, String incidentTitle,
                             Instant assignedAt, String assignedByName, Instant releasedAt,
                             String releasedByName, String releaseNote) {

        public boolean isOpen() {
            return releasedAt == null;
        }
    }

    /** A traffic reading recorded for a road. */
    public record TrafficReading(long id, long roadId, int volumeVph, double avgSpeedKmph,
                                 RoadEnums.Status roadStatus, String note, String recordedByName,
                                 Instant recordedAt) {
    }

    /** One audit/activity log line. */
    public record ActivityEntry(long id, Long actorId, String actorName, Role actorRole, String action,
                                String entityType, Long entityId, String details, Instant createdAt) {
    }

    /** One administrative setting. */
    public record Setting(String key, String value, String valueType, String label, String description,
                          Instant updatedAt) {
    }

    /** Stored scenario definition (display metadata; the logic lives in Java simulators). */
    public record ScenarioDefinition(String code, String name, String description, String targetKind,
                                     String defaultParametersJson, boolean enabled) {
    }

    /** Summary row of a stored simulation run (the full result JSON is loaded separately). */
    public record ScenarioRunSummary(long id, String scenarioCode, String scenarioName, String runMode,
                                     String runByName, double impactScore, String riskLevel, String summary,
                                     int durationMs, Instant createdAt) implements JsonSerializable {
        @Override
        public Map<String, Object> toJson() {
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("id", id);
            json.put("scenarioCode", scenarioCode);
            json.put("scenarioName", scenarioName);
            json.put("runMode", runMode);
            json.put("runByName", runByName);
            json.put("impactScore", impactScore);
            json.put("riskLevel", riskLevel);
            json.put("summary", summary);
            json.put("durationMs", durationMs);
            json.put("createdAt", createdAt);
            return json;
        }
    }
}
