package com.urbansync.dto;

import com.urbansync.model.ComplaintEnums;
import com.urbansync.model.IncidentCategory;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ResourceType;
import com.urbansync.model.RoadEnums;
import com.urbansync.model.Severity;
import com.urbansync.model.TrafficLevel;
import com.urbansync.util.Input;

/**
 * Validated search/filter criteria for each list screen. The same parsers are used by
 * the JSON list endpoints and the CSV exports, so both always apply identical rules.
 */
public final class Filters {

    private Filters() {
    }

    /** {@code scope}: "active" (default), "closed" or "all". */
    public record IncidentFilter(String q, IncidentStatus status, String scope, Severity severity,
                                 IncidentCategory category, Long zoneId, Integer days) {

        public static IncidentFilter from(Input in) {
            String scope = in.text("scope", "Scope", false, 10);
            if (scope != null && !scope.matches("active|closed|all")) {
                in.validator().add("scope", "Scope must be active, closed or all.");
                scope = null;
            }
            return new IncidentFilter(
                    in.text("q", "Search", false, 100),
                    in.enumValue("status", "Status", IncidentStatus.class, false),
                    scope == null ? "all" : scope,
                    in.enumValue("severity", "Severity", Severity.class, false),
                    in.enumValue("category", "Category", IncidentCategory.class, false),
                    in.id("zoneId", "Zone", false),
                    in.integer("days", "Date range", false, 1, 365));
        }
    }

    /** {@code residentId} is set by the server for residents and is never read from the request. */
    public record ComplaintFilter(String q, ComplaintEnums.Status status, ComplaintEnums.Category category,
                                  ComplaintEnums.Priority priority, Long zoneId, Boolean openOnly,
                                  Integer days, Long residentId) {

        public static ComplaintFilter from(Input in) {
            return new ComplaintFilter(
                    in.text("q", "Search", false, 100),
                    in.enumValue("status", "Status", ComplaintEnums.Status.class, false),
                    in.enumValue("category", "Category", ComplaintEnums.Category.class, false),
                    in.enumValue("priority", "Priority", ComplaintEnums.Priority.class, false),
                    in.id("zoneId", "Zone", false),
                    in.bool("openOnly", "Open only", false),
                    in.integer("days", "Date range", false, 1, 365),
                    null);
        }

        /** Returns a copy restricted to one resident's complaints. */
        public ComplaintFilter forResident(long id) {
            return new ComplaintFilter(q, status, category, priority, zoneId, openOnly, days, id);
        }
    }

    public record ResourceFilter(String q, ResourceType type, ResourceStatus status, Long zoneId) {

        public static ResourceFilter from(Input in) {
            return new ResourceFilter(
                    in.text("q", "Search", false, 100),
                    in.enumValue("type", "Type", ResourceType.class, false),
                    in.enumValue("status", "Status", ResourceStatus.class, false),
                    in.id("zoneId", "Zone", false));
        }
    }

    public record RoadFilter(String q, Long zoneId, RoadEnums.Status status, TrafficLevel level) {

        public static RoadFilter from(Input in) {
            return new RoadFilter(
                    in.text("q", "Search", false, 100),
                    in.id("zoneId", "Zone", false),
                    in.enumValue("status", "Status", RoadEnums.Status.class, false),
                    in.enumValue("level", "Traffic level", TrafficLevel.class, false));
        }
    }

    public record ActivityFilter(String q, String entityType, Integer days) {

        public static ActivityFilter from(Input in) {
            String entityType = in.text("entityType", "Entity type", false, 30);
            if (entityType != null && !entityType.matches("[A-Z_]{1,30}")) {
                in.validator().add("entityType", "Entity type is invalid.");
                entityType = null;
            }
            return new ActivityFilter(
                    in.text("q", "Search", false, 100),
                    entityType,
                    in.integer("days", "Date range", false, 1, 365));
        }
    }
}
