package com.urbansync.service;

import com.urbansync.analytics.ReadinessCalculator;
import com.urbansync.analytics.ReadinessCalculator.ReadinessSummary;
import com.urbansync.analytics.ZoneGeometry;
import com.urbansync.dao.IncidentDao;
import com.urbansync.dao.ResourceDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.ZoneDao;
import com.urbansync.dto.Filters.ResourceFilter;
import com.urbansync.exception.NotFoundException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.Incident;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.Records.Assignment;
import com.urbansync.model.Resource;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ResourceType;
import com.urbansync.model.Zone;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Input;
import com.urbansync.util.JsonSerializable;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Resource registry, readiness, and the transactional assign/release workflow. */
public class ResourceService {

    private final ResourceDao resources;
    private final IncidentDao incidents;
    private final ZoneDao zones;
    private final SettingsService settings;
    private final ActivityService activity;
    private final TransactionManager tx;
    private final Clock clock;

    public ResourceService(ResourceDao resources, IncidentDao incidents, ZoneDao zones, SettingsService settings,
                           ActivityService activity, TransactionManager tx, Clock clock) {
        this.resources = resources;
        this.incidents = incidents;
        this.zones = zones;
        this.settings = settings;
        this.activity = activity;
        this.tx = tx;
        this.clock = clock;
    }

    /** A ranked suggestion for an incident. */
    public record Suggestion(Resource resource, boolean matchesCategory, double distanceUnits, double etaMinutes)
            implements JsonSerializable {
        @Override
        public Map<String, Object> toJson() {
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("resource", resource);
            json.put("matchesCategory", matchesCategory);
            json.put("distanceUnits", Math.round(distanceUnits * 10) / 10.0);
            json.put("etaMinutes", Math.round(etaMinutes * 10) / 10.0);
            return json;
        }
    }

    public List<Resource> search(SessionUser user, ResourceFilter filter) {
        AccessPolicy.require(user, Permission.RESOURCE_VIEW);
        return tx.read(c -> resources.search(c, filter));
    }

    public Map<String, Object> detail(SessionUser user, long id) {
        AccessPolicy.require(user, Permission.RESOURCE_VIEW);
        return tx.read(c -> {
            Resource r = resources.findById(c, id).orElseThrow(() -> new NotFoundException("Resource not found."));
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("resource", r);
            json.put("assignments", resources.assignmentsForResource(c, id, 25));
            return json;
        });
    }

    public ReadinessSummary readiness(SessionUser user) {
        AccessPolicy.require(user, Permission.RESOURCE_VIEW);
        return tx.read(this::readiness);
    }

    public ReadinessSummary readiness(Connection c) throws SQLException {
        return ReadinessCalculator.calculate(resources.findAll(c), settings.load(c).readinessTargetPct());
    }

    public Resource create(SessionUser user, Input in) {
        AccessPolicy.require(user, Permission.RESOURCE_MANAGE);
        Resource draft = read(in);
        draft.setStatus(ResourceStatus.AVAILABLE);
        return tx.inTransaction(c -> {
            validateReferences(c, draft, 0);
            long id = resources.insert(c, draft);
            activity.record(c, user, "RESOURCE_CREATED", ActivityService.RESOURCE, id,
                    draft.getCode() + " " + draft.getName());
            return resources.findById(c, id).orElseThrow();
        });
    }

    public Resource update(SessionUser user, long id, Input in) {
        AccessPolicy.require(user, Permission.RESOURCE_MANAGE);
        Resource draft = read(in);
        return tx.inTransaction(c -> {
            Resource current = resources.findByIdForUpdate(c, id)
                    .orElseThrow(() -> new NotFoundException("Resource not found."));
            if (current.getStatus() == ResourceStatus.ASSIGNED && current.getResourceType() != draft.getResourceType()) {
                throw ValidationException.forField("resourceType", "The type of an assigned resource cannot change.");
            }
            validateReferences(c, draft, id);
            draft.setId(id);
            resources.updateDetails(c, draft);
            activity.record(c, user, "RESOURCE_UPDATED", ActivityService.RESOURCE, id, draft.getCode() + " details");
            return resources.findById(c, id).orElseThrow();
        });
    }

    public Resource changeStatus(SessionUser user, long id, Input in) {
        AccessPolicy.require(user, Permission.RESOURCE_MANAGE);
        ResourceStatus next = in.enumValue("status", "Status", ResourceStatus.class, true);
        String note = in.text("note", "Note", false, 255);
        in.validate();
        return tx.inTransaction(c -> {
            Resource current = resources.findByIdForUpdate(c, id)
                    .orElseThrow(() -> new NotFoundException("Resource not found."));
            AssignmentRules.checkManualStatusChange(current, next);
            if (current.getStatus() == next) {
                return current;
            }
            resources.updateStatus(c, id, next);
            if (current.getStatus() == ResourceStatus.MAINTENANCE) {
                resources.markMaintained(c, id, clock.instant());
            }
            activity.record(c, user, "RESOURCE_STATUS_CHANGED", ActivityService.RESOURCE, id,
                    current.getCode() + " " + current.getStatus() + " -> " + next + (note == null ? "" : " (" + note + ")"));
            return resources.findById(c, id).orElseThrow();
        });
    }

    /**
     * Assigns a resource to an incident in ONE transaction: lock both rows, check the rules,
     * insert the assignment, mark the resource ASSIGNED, move the incident to DISPATCHED when
     * it was waiting, and write history/audit. Any failure rolls everything back.
     */
    public Assignment assign(SessionUser user, long resourceId, Input in) {
        AccessPolicy.require(user, Permission.RESOURCE_ASSIGN);
        Long incidentId = in.id("incidentId", "Incident", true);
        in.validate();
        return tx.inTransaction(c -> {
            // Lock order is always incident -> resource (as in incident status changes) to avoid deadlocks.
            Incident incident = incidents.findByIdForUpdate(c, incidentId)
                    .orElseThrow(() -> new NotFoundException("Incident not found."));
            Resource resource = resources.findByIdForUpdate(c, resourceId)
                    .orElseThrow(() -> new NotFoundException("Resource not found."));
            AssignmentRules.checkAssignable(resource, incident, resources.findOpenAssignment(c, resourceId));

            resources.insertAssignment(c, resourceId, incidentId, user.id());
            resources.updateStatus(c, resourceId, ResourceStatus.ASSIGNED);
            incidents.addHistory(c, incidentId, user.id(), "RESOURCE_ASSIGNED", null, resource.getCode(), null);

            IncidentStatus next = AssignmentRules.statusAfterAssignment(incident.getStatus());
            if (next != incident.getStatus()) {
                incidents.updateStatus(c, incidentId, next, null);
                incidents.addHistory(c, incidentId, user.id(), "STATUS_CHANGED", incident.getStatus().name(),
                        next.name(), "First resource assigned");
            }
            activity.record(c, user, "RESOURCE_ASSIGNED", ActivityService.RESOURCE, resourceId,
                    resource.getCode() + " -> " + incident.getReferenceCode());
            return resources.findOpenAssignment(c, resourceId).orElseThrow();
        });
    }

    /** Releases a resource's open assignment and makes it AVAILABLE again (one transaction). */
    public Resource release(SessionUser user, long resourceId, Input in) {
        AccessPolicy.require(user, Permission.RESOURCE_ASSIGN);
        String note = in.text("note", "Note", false, 255);
        in.validate();
        return tx.inTransaction(c -> {
            Resource resource = resources.findByIdForUpdate(c, resourceId)
                    .orElseThrow(() -> new NotFoundException("Resource not found."));
            Assignment open = resources.findOpenAssignment(c, resourceId)
                    .orElseThrow(() -> ValidationException.forField("resource", resource.getCode() + " is not assigned."));
            releaseOne(c, user, open, note == null ? "Released by operator" : note);
            return resources.findById(c, resourceId).orElseThrow();
        });
    }

    /** Releases every open assignment of an incident; must run inside the caller's transaction. */
    void releaseOpenAssignments(Connection c, SessionUser user, long incidentId, String note) throws SQLException {
        for (Assignment a : resources.openAssignmentsForIncident(c, incidentId)) {
            resources.findByIdForUpdate(c, a.resourceId());
            releaseOne(c, user, a, note);
        }
    }

    private void releaseOne(Connection c, SessionUser user, Assignment a, String note) throws SQLException {
        Instant now = clock.instant();
        resources.releaseAssignment(c, a.id(), user.id(), note, now);
        resources.updateStatus(c, a.resourceId(), ResourceStatus.AVAILABLE);
        incidents.addHistory(c, a.incidentId(), user.id(), "RESOURCE_RELEASED", a.resourceCode(), null, note);
        activity.record(c, user, "RESOURCE_RELEASED", ActivityService.RESOURCE, a.resourceId(),
                a.resourceCode() + " released from " + a.incidentRef());
    }

    /**
     * Ranks AVAILABLE resources for an incident with a PriorityQueue: units whose type
     * normally responds to the incident's category first, then by estimated arrival time,
     * then by code (deterministic).
     */
    public List<Suggestion> suggestions(Connection c, Incident incident, int limit) throws SQLException {
        Map<Long, Zone> zoneMap = zones.findAll(c).stream().collect(Collectors.toMap(Zone::getId, Function.identity()));
        Zone target = zoneMap.get(incident.getZoneId());
        int base = settings.load(c).baseResponseMinutes();
        PriorityQueue<Suggestion> queue = new PriorityQueue<>(Comparator
                .comparing(Suggestion::matchesCategory).reversed()
                .thenComparingDouble(Suggestion::etaMinutes)
                .thenComparing(s -> s.resource().getCode()));
        for (Resource r : resources.findAll(c)) {
            if (!r.isAvailable()) {
                continue;
            }
            Zone home = zoneMap.get(r.getHomeZoneId());
            double distance = home == null || target == null ? 0 : ZoneGeometry.distance(home, target);
            boolean matches = incident.getCategory().respondingTypes().contains(r.getResourceType());
            queue.offer(new Suggestion(r, matches, distance, ZoneGeometry.travelMinutes(distance, base)));
        }
        List<Suggestion> result = new ArrayList<>();
        while (!queue.isEmpty() && result.size() < limit) {
            result.add(queue.poll());
        }
        return result;
    }

    private static Resource read(Input in) {
        Resource r = new Resource();
        String code = in.text("code", "Code", true, 16);
        if (code != null && !code.matches("[A-Z0-9-]{2,16}")) {
            in.validator().add("code", "Code may contain upper-case letters, digits and dashes (2-16).");
        }
        r.setCode(code);
        r.setName(in.text("name", "Name", true, 120));
        r.setResourceType(in.enumValue("resourceType", "Type", ResourceType.class, true));
        Long zone = in.id("homeZoneId", "Home zone", true);
        r.setHomeZoneId(zone == null ? 0 : zone);
        Integer crew = in.integer("crewSize", "Crew size", true, 1, 20);
        r.setCrewSize(crew == null ? 0 : crew);
        r.setNotes(in.text("notes", "Notes", false, 255));
        in.validate();
        return r;
    }

    private void validateReferences(Connection c, Resource r, long excludeId) throws SQLException {
        if (!zones.exists(c, r.getHomeZoneId())) {
            throw ValidationException.forField("homeZoneId", "Select a valid zone.");
        }
        if (resources.codeExists(c, r.getCode(), excludeId)) {
            throw ValidationException.forField("code", "Another resource already uses this code.");
        }
    }
}
