package com.urbansync.service;

import com.urbansync.dao.AlertDao;
import com.urbansync.dao.IncidentDao;
import com.urbansync.dao.ResourceDao;
import com.urbansync.dao.RoadDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.ZoneDao;
import com.urbansync.dto.Filters.IncidentFilter;
import com.urbansync.dto.PageRequest;
import com.urbansync.dto.PageResult;
import com.urbansync.exception.ConflictException;
import com.urbansync.exception.NotFoundException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.AlertEnums;
import com.urbansync.model.Incident;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.Road;
import com.urbansync.model.Severity;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Input;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Incident management: CRUD, status workflow, prioritisation and history. */
public class IncidentService {

    private final IncidentDao incidents;
    private final ZoneDao zones;
    private final RoadDao roads;
    private final ResourceDao resourceDao;
    private final AlertDao alertDao;
    private final ResourceService resources;
    private final AlertService alerts;
    private final ActivityService activity;
    private final TransactionManager tx;
    private final Clock clock;

    public IncidentService(IncidentDao incidents, ZoneDao zones, RoadDao roads, ResourceDao resourceDao,
                           AlertDao alertDao, ResourceService resources, AlertService alerts, ActivityService activity,
                           TransactionManager tx, Clock clock) {
        this.incidents = incidents;
        this.zones = zones;
        this.roads = roads;
        this.resourceDao = resourceDao;
        this.alertDao = alertDao;
        this.resources = resources;
        this.alerts = alerts;
        this.activity = activity;
        this.tx = tx;
        this.clock = clock;
    }

    public PageResult<Incident> search(SessionUser user, IncidentFilter filter, PageRequest page) {
        AccessPolicy.require(user, Permission.INCIDENT_VIEW);
        return tx.read(c -> incidents.search(c, filter, page));
    }

    /** Incident with its history, assignments and (while active) suggested resources. */
    public Map<String, Object> detail(SessionUser user, long id) {
        AccessPolicy.require(user, Permission.INCIDENT_VIEW);
        return tx.read(c -> {
            Incident incident = incidents.findById(c, id).orElseThrow(() -> new NotFoundException("Incident not found."));
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("incident", incident);
            json.put("history", incidents.history(c, id));
            json.put("assignments", resourceDao.assignmentsForIncident(c, id));
            json.put("suggestions", incident.getStatus().isActive() ? resources.suggestions(c, incident, 6) : List.of());
            return json;
        });
    }

    /** Dispatch queue (awaiting dispatch) and the full ranking of active incidents. */
    public Map<String, Object> queue(SessionUser user) {
        AccessPolicy.require(user, Permission.INCIDENT_VIEW);
        List<Incident> active = tx.read(incidents::findActive);
        Instant now = clock.instant();
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("next", IncidentTriage.next(active).orElse(null));
        json.put("awaitingDispatch", IncidentTriage.rank(active, IncidentTriage.AWAITING_DISPATCH, now));
        json.put("active", IncidentTriage.rank(active, IncidentTriage.ACTIVE, now));
        json.put("rules", List.of("Higher severity first", "Higher urgency first", "More people affected first",
                "Older incident first", "Lower incident number first (final tie-breaker)"));
        return json;
    }

    public Incident create(SessionUser user, Input in) {
        AccessPolicy.require(user, Permission.INCIDENT_CREATE);
        Incident draft = IncidentRules.read(in, true);
        draft.setStatus(IncidentStatus.REPORTED);
        draft.setReportedById(user.id());
        return tx.inTransaction(c -> {
            checkLocation(c, draft.getZoneId(), draft.getRoadId());
            long id = incidents.insert(c, draft);
            incidents.addHistory(c, id, user.id(), "CREATED", null, IncidentStatus.REPORTED.name(),
                    draft.getSeverity() + " / urgency " + draft.getUrgency());
            Incident saved = incidents.findById(c, id).orElseThrow();
            activity.record(c, user, "INCIDENT_CREATED", ActivityService.INCIDENT, id,
                    saved.getReferenceCode() + " " + saved.getTitle());
            if (saved.getSeverity() == Severity.CRITICAL) {
                raiseCriticalAlert(c, saved);
            }
            return saved;
        });
    }

    public Incident update(SessionUser user, long id, Input in) {
        AccessPolicy.require(user, Permission.INCIDENT_EDIT);
        Incident draft = IncidentRules.read(in, false);
        return tx.inTransaction(c -> {
            Incident current = incidents.findByIdForUpdate(c, id)
                    .orElseThrow(() -> new NotFoundException("Incident not found."));
            if (!current.getStatus().isActive() && current.getStatus() != IncidentStatus.RESOLVED) {
                throw new ConflictException("A " + current.getStatus() + " incident can no longer be edited.");
            }
            checkLocation(c, draft.getZoneId(), draft.getRoadId());
            List<String> changed = changedFields(current, draft);
            if (changed.isEmpty()) {
                return current;
            }
            draft.setId(id);
            incidents.updateDetails(c, draft);
            incidents.addHistory(c, id, user.id(), "UPDATED", null, null, "Changed: " + String.join(", ", changed));
            activity.record(c, user, "INCIDENT_UPDATED", ActivityService.INCIDENT, id,
                    current.getReferenceCode() + " changed " + String.join(", ", changed));
            return incidents.findById(c, id).orElseThrow();
        });
    }

    public Incident changeStatus(SessionUser user, long id, Input in) {
        AccessPolicy.require(user, Permission.INCIDENT_STATUS);
        IncidentStatus next = in.enumValue("status", "Status", IncidentStatus.class, true);
        String note = in.text("note", "Note", false, 500);
        in.validate();
        return tx.inTransaction(c -> {
            Incident current = incidents.findByIdForUpdate(c, id)
                    .orElseThrow(() -> new NotFoundException("Incident not found."));
            IncidentStatus from = current.getStatus();
            if (!from.canMoveTo(next)) {
                throw new ConflictException("An incident cannot move from " + from + " to " + next + ".");
            }
            int open = resourceDao.openAssignmentsForIncident(c, id).size();
            if (next == IncidentStatus.DISPATCHED && open == 0) {
                throw ValidationException.forField("status", "Assign at least one resource before marking the "
                        + "incident as DISPATCHED.");
            }
            Instant now = clock.instant();
            if (next.isTerminalForResources() && open > 0) {
                resources.releaseOpenAssignments(c, user, id, "Incident " + next.name().toLowerCase());
            }
            Instant resolvedAt = next.isTerminalForResources() ? now : null;
            incidents.updateStatus(c, id, next, resolvedAt);
            incidents.addHistory(c, id, user.id(), "STATUS_CHANGED", from.name(), next.name(), note);
            activity.record(c, user, "INCIDENT_STATUS_CHANGED", ActivityService.INCIDENT, id,
                    current.getReferenceCode() + " " + from + " -> " + next);
            if (next.isTerminalForResources()) {
                alertDao.deactivateBySource(c, AlertEnums.Source.INCIDENT, id);
            }
            return incidents.findById(c, id).orElseThrow();
        });
    }

    public Incident changePriority(SessionUser user, long id, Input in) {
        AccessPolicy.require(user, Permission.INCIDENT_PRIORITY);
        Severity severity = in.enumValue("severity", "Severity", Severity.class, true);
        Integer urgency = in.integer("urgency", "Urgency", true, 1, 5);
        String note = in.text("note", "Note", false, 500);
        in.validate();
        return tx.inTransaction(c -> {
            Incident current = incidents.findByIdForUpdate(c, id)
                    .orElseThrow(() -> new NotFoundException("Incident not found."));
            if (!current.getStatus().isActive()) {
                throw new ConflictException("Priority can only be changed while the incident is active.");
            }
            if (current.getSeverity() == severity && current.getUrgency() == urgency) {
                return current;
            }
            incidents.updatePriority(c, id, severity, urgency);
            incidents.addHistory(c, id, user.id(), "PRIORITY_CHANGED",
                    current.getSeverity() + " / urgency " + current.getUrgency(),
                    severity + " / urgency " + urgency, note);
            activity.record(c, user, "INCIDENT_PRIORITY_CHANGED", ActivityService.INCIDENT, id,
                    current.getReferenceCode() + " " + current.getSeverity() + "/" + current.getUrgency()
                            + " -> " + severity + "/" + urgency);
            Incident saved = incidents.findById(c, id).orElseThrow();
            if (severity == Severity.CRITICAL && current.getSeverity() != Severity.CRITICAL) {
                raiseCriticalAlert(c, saved);
            }
            return saved;
        });
    }

    public void delete(SessionUser user, long id) {
        AccessPolicy.require(user, Permission.INCIDENT_DELETE);
        tx.inTransaction(c -> {
            Incident current = incidents.findByIdForUpdate(c, id)
                    .orElseThrow(() -> new NotFoundException("Incident not found."));
            if (!resourceDao.openAssignmentsForIncident(c, id).isEmpty()) {
                throw new ConflictException("Release the assigned resources before deleting this incident.");
            }
            alertDao.deactivateBySource(c, AlertEnums.Source.INCIDENT, id);
            incidents.delete(c, id);
            activity.record(c, user, "INCIDENT_DELETED", ActivityService.INCIDENT, id,
                    current.getReferenceCode() + " " + current.getTitle());
            return null;
        });
    }

    private void raiseCriticalAlert(Connection c, Incident i) throws SQLException {
        if (!alertDao.existsActiveForSource(c, AlertEnums.Source.INCIDENT, i.getId(), AlertEnums.Audience.STAFF)) {
            alerts.raise(c, "Critical incident: " + i.getTitle(),
                    i.getReferenceCode() + " in " + i.getZoneName() + " is CRITICAL and needs immediate attention.",
                    AlertEnums.Severity.CRITICAL, AlertEnums.Audience.STAFF, i.getZoneId(),
                    AlertEnums.Source.INCIDENT, i.getId());
        }
    }

    /** Zone must exist; an optional road must exist and touch that zone. */
    private void checkLocation(Connection c, long zoneId, Long roadId) throws SQLException {
        if (!zones.exists(c, zoneId)) {
            throw ValidationException.forField("zoneId", "Select a valid zone.");
        }
        if (roadId != null) {
            Road road = roads.findById(c, roadId)
                    .orElseThrow(() -> ValidationException.forField("roadId", "Select a valid road."));
            if (!road.touchesZone(zoneId)) {
                throw ValidationException.forField("roadId", road.getName() + " does not pass through the selected zone.");
            }
        }
    }

    private static List<String> changedFields(Incident a, Incident b) {
        List<String> changed = new ArrayList<>();
        if (!Objects.equals(a.getTitle(), b.getTitle())) {
            changed.add("title");
        }
        if (!Objects.equals(a.getDescription(), b.getDescription())) {
            changed.add("description");
        }
        if (a.getCategory() != b.getCategory()) {
            changed.add("category");
        }
        if (a.getAffectedPeople() != b.getAffectedPeople()) {
            changed.add("affected people");
        }
        if (a.getZoneId() != b.getZoneId()) {
            changed.add("zone");
        }
        if (!Objects.equals(a.getRoadId(), b.getRoadId())) {
            changed.add("road");
        }
        if (!Objects.equals(a.getLocationNote(), b.getLocationNote())) {
            changed.add("location");
        }
        return changed;
    }
}
