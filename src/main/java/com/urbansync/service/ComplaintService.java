package com.urbansync.service;

import com.urbansync.dao.ComplaintDao;
import com.urbansync.dao.IncidentDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.ZoneDao;
import com.urbansync.dto.Filters.ComplaintFilter;
import com.urbansync.dto.PageRequest;
import com.urbansync.dto.PageResult;
import com.urbansync.exception.AccessDeniedException;
import com.urbansync.exception.ConflictException;
import com.urbansync.exception.NotFoundException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.Complaint;
import com.urbansync.model.ComplaintEnums;
import com.urbansync.model.Incident;
import com.urbansync.model.IncidentCategory;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.Records.ComplaintHistoryEntry;
import com.urbansync.model.Severity;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Input;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Citizen complaints.
 *
 * <p><b>Ownership rule:</b> a resident can only list, read or export complaints whose
 * {@code resident_id} is their own user id. The id always comes from the server-side
 * session, never from the request. A resident asking for someone else's complaint gets
 * "not found" (404), which also avoids revealing that the complaint exists.</p>
 */
public class ComplaintService {

    private final ComplaintDao complaints;
    private final IncidentDao incidents;
    private final ZoneDao zones;
    private final ActivityService activity;
    private final TransactionManager tx;
    private final Clock clock;

    public ComplaintService(ComplaintDao complaints, IncidentDao incidents, ZoneDao zones, ActivityService activity,
                            TransactionManager tx, Clock clock) {
        this.complaints = complaints;
        this.incidents = incidents;
        this.zones = zones;
        this.activity = activity;
        this.tx = tx;
        this.clock = clock;
    }

    /**
     * Returns the filter the user is allowed to run: residents are always restricted to
     * their own complaints; staff may see all. Throws if the user may see none.
     */
    public static ComplaintFilter scopeFilter(SessionUser user, ComplaintFilter requested) {
        if (user.can(Permission.COMPLAINT_VIEW_ALL)) {
            return requested;
        }
        if (user.can(Permission.COMPLAINT_VIEW_OWN)) {
            return requested.forResident(user.id());
        }
        throw new AccessDeniedException("You do not have permission to view complaints.");
    }

    /** True when the user may read this complaint. */
    public static boolean canView(SessionUser user, Complaint complaint) {
        return user.can(Permission.COMPLAINT_VIEW_ALL)
                || (user.can(Permission.COMPLAINT_VIEW_OWN) && complaint.isOwnedBy(user.id()));
    }

    public PageResult<Complaint> search(SessionUser user, ComplaintFilter filter, PageRequest page) {
        AccessPolicy.require(user, Permission.PUBLIC_INFO_VIEW);
        ComplaintFilter scoped = scopeFilter(user, filter);
        return tx.read(c -> complaints.search(c, scoped, page));
    }

    public Map<String, Object> detail(SessionUser user, long id) {
        AccessPolicy.require(user, Permission.PUBLIC_INFO_VIEW);
        return tx.read(c -> {
            Complaint complaint = complaints.findById(c, id)
                    .filter(x -> canView(user, x))
                    .orElseThrow(() -> new NotFoundException("Complaint not found."));
            List<ComplaintHistoryEntry> history = complaints.history(c, id);
            if (user.isResident()) {
                history = history.stream().map(ComplaintHistoryEntry::toResidentView).toList();
            }
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("complaint", complaint);
            json.put("history", history);
            json.put("allowedNextStatuses", user.can(Permission.COMPLAINT_REVIEW)
                    ? java.util.Arrays.stream(ComplaintEnums.Status.values())
                    .filter(s -> complaint.getStatus().canMoveTo(s)).toList()
                    : List.of());
            return json;
        });
    }

    public Map<ComplaintEnums.Status, Long> statusCounts(SessionUser user) {
        AccessPolicy.require(user, Permission.PUBLIC_INFO_VIEW);
        Long residentId = user.can(Permission.COMPLAINT_VIEW_ALL) ? null : user.id();
        if (residentId != null && !user.can(Permission.COMPLAINT_VIEW_OWN)) {
            throw new AccessDeniedException("You do not have permission to view complaints.");
        }
        return tx.read(c -> complaints.countByStatus(c, residentId));
    }

    /** Residents submit complaints; priority is set by staff later (MEDIUM by default). */
    public Complaint submit(SessionUser user, Input in) {
        AccessPolicy.require(user, Permission.COMPLAINT_SUBMIT);
        Complaint x = new Complaint();
        x.setCategory(in.enumValue("category", "Category", ComplaintEnums.Category.class, true));
        String title = in.text("title", "Title", true, 160);
        if (title != null && title.length() < 5) {
            in.validator().add("title", "Title must be at least 5 characters.");
        }
        x.setTitle(title);
        String description = in.text("description", "Description", true, 4000);
        if (description != null && description.length() < 10) {
            in.validator().add("description", "Please describe the problem in at least 10 characters.");
        }
        x.setDescription(description);
        Long zoneId = in.id("zoneId", "Zone", true);
        x.setZoneId(zoneId == null ? 0 : zoneId);
        x.setLocationNote(in.text("locationNote", "Location", false, 255));
        in.validate();
        x.setResidentId(user.id());
        x.setPriority(ComplaintEnums.Priority.MEDIUM);
        x.setStatus(ComplaintEnums.Status.SUBMITTED);
        return tx.inTransaction(c -> {
            if (!zones.exists(c, x.getZoneId())) {
                throw ValidationException.forField("zoneId", "Select a valid zone.");
            }
            long id = complaints.insert(c, x);
            complaints.addHistory(c, id, user.id(), user.role(), null, ComplaintEnums.Status.SUBMITTED, "Complaint submitted");
            Complaint saved = complaints.findById(c, id).orElseThrow();
            activity.record(c, user, "COMPLAINT_SUBMITTED", ActivityService.COMPLAINT, id,
                    saved.getReferenceCode() + " " + saved.getCategory());
            return saved;
        });
    }

    public Complaint changeStatus(SessionUser user, long id, Input in) {
        AccessPolicy.require(user, Permission.COMPLAINT_REVIEW);
        ComplaintEnums.Status next = in.enumValue("status", "Status", ComplaintEnums.Status.class, true);
        String note = in.text("note", "Note", false, 1000);
        String resolution = in.text("resolutionNote", "Resolution note", false, 1000);
        if ((next == ComplaintEnums.Status.RESOLVED || next == ComplaintEnums.Status.REJECTED) && resolution == null) {
            in.validator().add("resolutionNote", "Explain the outcome to the resident.");
        }
        in.validate();
        return tx.inTransaction(c -> {
            Complaint current = complaints.findByIdForUpdate(c, id)
                    .orElseThrow(() -> new NotFoundException("Complaint not found."));
            if (!current.getStatus().canMoveTo(next)) {
                throw new ConflictException("A complaint cannot move from " + current.getStatus() + " to " + next + ".");
            }
            boolean closing = next == ComplaintEnums.Status.RESOLVED || next == ComplaintEnums.Status.REJECTED;
            Instant resolvedAt = closing ? clock.instant() : null;
            String storedResolution = closing ? resolution : current.getResolutionNote();
            complaints.updateStatus(c, id, next, storedResolution, resolvedAt);
            complaints.addHistory(c, id, user.id(), user.role(), current.getStatus(), next,
                    closing ? resolution : note);
            activity.record(c, user, "COMPLAINT_STATUS_CHANGED", ActivityService.COMPLAINT, id,
                    current.getReferenceCode() + " " + current.getStatus() + " -> " + next);
            return complaints.findById(c, id).orElseThrow();
        });
    }

    public Complaint changePriority(SessionUser user, long id, Input in) {
        AccessPolicy.require(user, Permission.COMPLAINT_REVIEW);
        ComplaintEnums.Priority priority = in.enumValue("priority", "Priority", ComplaintEnums.Priority.class, true);
        in.validate();
        return tx.inTransaction(c -> {
            Complaint current = complaints.findByIdForUpdate(c, id)
                    .orElseThrow(() -> new NotFoundException("Complaint not found."));
            if (!current.getStatus().isOpen()) {
                throw new ConflictException("Priority can only be changed while the complaint is open.");
            }
            complaints.updatePriority(c, id, priority);
            activity.record(c, user, "COMPLAINT_PRIORITY_CHANGED", ActivityService.COMPLAINT, id,
                    current.getReferenceCode() + " " + current.getPriority() + " -> " + priority);
            return complaints.findById(c, id).orElseThrow();
        });
    }

    /**
     * Escalates a complaint into a new incident (ADMIN). In one transaction: create the
     * incident, link it, move the complaint to IN_PROGRESS and record history on both.
     */
    public Map<String, Object> escalate(SessionUser user, long id, Input in) {
        AccessPolicy.require(user, Permission.COMPLAINT_ESCALATE);
        Severity severity = in.enumValue("severity", "Severity", Severity.class, true);
        Integer urgency = in.integer("urgency", "Urgency", true, 1, 5);
        IncidentCategory category = in.enumValue("category", "Incident category", IncidentCategory.class, true);
        in.validate();
        return tx.inTransaction(c -> {
            Complaint complaint = complaints.findByIdForUpdate(c, id)
                    .orElseThrow(() -> new NotFoundException("Complaint not found."));
            if (complaint.getLinkedIncidentId() != null) {
                throw new ConflictException("This complaint is already linked to " + complaint.getLinkedIncidentRef() + ".");
            }
            if (!complaint.getStatus().isOpen()) {
                throw new ConflictException("Only open complaints can be escalated.");
            }
            Incident incident = new Incident();
            incident.setTitle(complaint.getTitle());
            incident.setDescription(complaint.getDescription() + "\n\n(Escalated from complaint "
                    + complaint.getReferenceCode() + ")");
            incident.setCategory(category);
            incident.setSeverity(severity);
            incident.setUrgency(urgency);
            incident.setAffectedPeople(0);
            incident.setStatus(IncidentStatus.REPORTED);
            incident.setZoneId(complaint.getZoneId());
            incident.setLocationNote(complaint.getLocationNote());
            incident.setReportedById(user.id());
            long incidentId = incidents.insert(c, incident);
            incidents.addHistory(c, incidentId, user.id(), "CREATED", null, "REPORTED",
                    "Escalated from complaint " + complaint.getReferenceCode());
            complaints.linkIncident(c, id, incidentId);
            if (complaint.getStatus() != ComplaintEnums.Status.IN_PROGRESS) {
                ComplaintEnums.Status next = complaint.getStatus().canMoveTo(ComplaintEnums.Status.IN_PROGRESS)
                        ? ComplaintEnums.Status.IN_PROGRESS : complaint.getStatus();
                complaints.updateStatus(c, id, next, complaint.getResolutionNote(), null);
                complaints.addHistory(c, id, user.id(), user.role(), complaint.getStatus(), next,
                        "Escalated to a city incident for action");
            }
            Incident saved = incidents.findById(c, incidentId).orElseThrow();
            activity.record(c, user, "COMPLAINT_ESCALATED", ActivityService.COMPLAINT, id,
                    complaint.getReferenceCode() + " -> " + saved.getReferenceCode());
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("complaint", complaints.findById(c, id).orElseThrow());
            json.put("incident", saved);
            return json;
        });
    }
}
