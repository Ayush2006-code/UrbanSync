package com.urbansync.service;

import com.urbansync.dao.ActivityDao;
import com.urbansync.dao.ComplaintDao;
import com.urbansync.dao.IncidentDao;
import com.urbansync.dao.ResourceDao;
import com.urbansync.dao.RoadDao;
import com.urbansync.dao.ScenarioDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dto.Filters;
import com.urbansync.dto.PageRequest;
import com.urbansync.dto.PageResult;
import com.urbansync.exception.NotFoundException;
import com.urbansync.model.Complaint;
import com.urbansync.model.Incident;
import com.urbansync.model.Records.ActivityEntry;
import com.urbansync.model.Records.ScenarioRunSummary;
import com.urbansync.model.Resource;
import com.urbansync.model.Road;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;
import com.urbansync.util.CsvWriter;
import com.urbansync.util.Input;

import java.io.Writer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * CSV exports. Every export applies the same permission checks and the same validated
 * filters as the corresponding list screen; resident complaint exports are always
 * restricted to the resident's own complaints.
 */
public class ReportService {

    public static final int MAX_ROWS = 5000;

    /** Exportable datasets and the permission each requires (in addition to REPORT_EXPORT). */
    public enum ReportType {
        INCIDENTS(Permission.INCIDENT_VIEW),
        COMPLAINTS(null), // VIEW_ALL or VIEW_OWN, enforced through the ownership scope
        RESOURCES(Permission.RESOURCE_VIEW),
        ROADS(Permission.TRAFFIC_VIEW),
        ACTIVITY(Permission.ACTIVITY_VIEW_OPERATIONAL),
        SIMULATIONS(Permission.SIMULATION_VIEW);

        private final Permission required;

        ReportType(Permission required) {
            this.required = required;
        }

        public static ReportType fromPath(String name) {
            try {
                return valueOf(name.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException | NullPointerException e) {
                throw new NotFoundException("Unknown report.");
            }
        }
    }

    private final IncidentDao incidents;
    private final ComplaintDao complaints;
    private final ResourceDao resources;
    private final RoadDao roads;
    private final ActivityDao activityDao;
    private final ScenarioDao scenarios;
    private final ActivityService activity;
    private final TransactionManager tx;

    public ReportService(IncidentDao incidents, ComplaintDao complaints, ResourceDao resources, RoadDao roads,
                         ActivityDao activityDao, ScenarioDao scenarios, ActivityService activity, TransactionManager tx) {
        this.incidents = incidents;
        this.complaints = complaints;
        this.resources = resources;
        this.roads = roads;
        this.activityDao = activityDao;
        this.scenarios = scenarios;
        this.activity = activity;
        this.tx = tx;
    }

    /** Throws 401/403 unless the user may export this report type. Pure; unit-tested. */
    public static void authorize(SessionUser user, ReportType type) {
        AccessPolicy.require(user, Permission.REPORT_EXPORT);
        if (type == ReportType.COMPLAINTS) {
            if (!user.can(Permission.COMPLAINT_VIEW_ALL)) {
                AccessPolicy.require(user, Permission.COMPLAINT_VIEW_OWN);
            }
        } else {
            AccessPolicy.require(user, type.required);
        }
    }

    public static String fileName(ReportType type) {
        return "urbansync-" + type.name().toLowerCase(Locale.ROOT) + "-" + LocalDate.now() + ".csv";
    }

    /**
     * Validates the filters and loads the rows BEFORE anything is written, so an invalid
     * request produces a clean 400/403 instead of a half-written file.
     */
    public List<List<Object>> rows(SessionUser user, ReportType type, Input in) {
        authorize(user, type);
        List<List<Object>> rows = switch (type) {
            case INCIDENTS -> incidentRows(Filters.IncidentFilter.from(in), in);
            case COMPLAINTS -> complaintRows(ComplaintService.scopeFilter(user, Filters.ComplaintFilter.from(in)), in);
            case RESOURCES -> resourceRows(Filters.ResourceFilter.from(in), in);
            case ROADS -> roadRows(Filters.RoadFilter.from(in), in);
            case ACTIVITY -> activityRows(user, Filters.ActivityFilter.from(in), in);
            case SIMULATIONS -> simulationRows(in);
        };
        activity.recordStandalone(user, "REPORT_EXPORTED", reportEntity(type), null,
                type.name() + " CSV (" + (rows.size() - 1) + " rows)");
        return rows;
    }

    public static void write(List<List<Object>> rows, Writer out) {
        CsvWriter csv = new CsvWriter(out);
        rows.forEach(csv::writeRow);
    }

    private static String reportEntity(ReportType type) {
        return switch (type) {
            case INCIDENTS -> ActivityService.INCIDENT;
            case COMPLAINTS -> ActivityService.COMPLAINT;
            case RESOURCES -> ActivityService.RESOURCE;
            case ROADS -> ActivityService.ROAD;
            case SIMULATIONS -> ActivityService.SIMULATION;
            case ACTIVITY -> ActivityService.AUTH;
        };
    }

    private List<List<Object>> incidentRows(Filters.IncidentFilter f, Input in) {
        in.validate();
        List<Incident> list = tx.read(c -> incidents.searchAll(c, f, MAX_ROWS));
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Reference", "Title", "Category", "Severity", "Urgency", "Status", "Zone", "Road",
                "Affected people", "Active assignments", "Created", "Resolved"));
        for (Incident i : list) {
            rows.add(asList(i.getReferenceCode(), i.getTitle(), i.getCategory(), i.getSeverity(), i.getUrgency(),
                    i.getStatus(), i.getZoneName(), i.getRoadName(), i.getAffectedPeople(), i.getActiveAssignments(),
                    i.getCreatedAt(), i.getResolvedAt()));
        }
        return rows;
    }

    private List<List<Object>> complaintRows(Filters.ComplaintFilter f, Input in) {
        in.validate();
        List<Complaint> list = tx.read(c -> complaints.searchAll(c, f, MAX_ROWS));
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Reference", "Title", "Category", "Priority", "Status", "Zone", "Resident",
                "Linked incident", "Resolution", "Submitted", "Resolved"));
        for (Complaint x : list) {
            rows.add(asList(x.getReferenceCode(), x.getTitle(), x.getCategory(), x.getPriority(), x.getStatus(),
                    x.getZoneName(), x.getResidentName(), x.getLinkedIncidentRef(), x.getResolutionNote(),
                    x.getCreatedAt(), x.getResolvedAt()));
        }
        return rows;
    }

    private List<List<Object>> resourceRows(Filters.ResourceFilter f, Input in) {
        in.validate();
        List<Resource> list = tx.read(c -> resources.search(c, f));
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Code", "Name", "Type", "Status", "Home zone", "Crew", "Current incident",
                "Last maintenance"));
        for (Resource r : list) {
            rows.add(asList(r.getCode(), r.getName(), r.getResourceType(), r.getStatus(), r.getHomeZoneName(),
                    r.getCrewSize(), r.getCurrentIncidentRef(), r.getLastMaintenanceAt()));
        }
        return rows;
    }

    private List<List<Object>> roadRows(Filters.RoadFilter f, Input in) {
        in.validate();
        List<Road> list = tx.read(c -> roads.search(c, f)).stream()
                .filter(r -> f.level() == null || r.trafficLevel() == f.level()).toList();
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Code", "Name", "Type", "From zone", "To zone", "Lanes", "Capacity (veh/h)",
                "Volume (veh/h)", "Congestion (%)", "Traffic level", "Avg speed (km/h)", "Status", "Reason", "Updated"));
        for (Road r : list) {
            rows.add(asList(r.getCode(), r.getName(), r.getRoadType(), r.getFromZoneName(), r.getToZoneName(),
                    r.getLanes(), r.getCapacityVph(), r.getCurrentVolumeVph(),
                    Math.round(r.congestionRatio() * 1000) / 10.0, r.trafficLevel(), r.getAvgSpeedKmph(),
                    r.getStatus(), r.getStatusReason(), r.getUpdatedAt()));
        }
        return rows;
    }

    private List<List<Object>> activityRows(SessionUser user, Filters.ActivityFilter f, Input in) {
        in.validate();
        Set<String> allowed = user.can(Permission.ACTIVITY_VIEW_ALL) ? null : ActivityService.OPERATIONAL_TYPES;
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Time", "Actor", "Role", "Action", "Entity", "Entity id", "Details"));
        tx.read(c -> {
            for (int page = 1; rows.size() <= MAX_ROWS; page++) {
                PageResult<ActivityEntry> result = activityDao.search(c, f, allowed,
                        new PageRequest(page, PageRequest.MAX_SIZE, null, false));
                for (ActivityEntry e : result.items()) {
                    rows.add(asList(e.createdAt(), e.actorName(), e.actorRole(), e.action(), e.entityType(),
                            e.entityId(), e.details()));
                }
                if (page >= result.totalPages()) {
                    break;
                }
            }
            return null;
        });
        return rows;
    }

    private List<List<Object>> simulationRows(Input in) {
        in.validate();
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("Run", "Scenario", "Mode", "Run by", "Impact score", "Risk", "Summary", "Duration (ms)",
                "Created"));
        tx.read(c -> {
            for (int page = 1; rows.size() <= MAX_ROWS; page++) {
                PageResult<ScenarioRunSummary> result = scenarios.runs(c, null,
                        new PageRequest(page, PageRequest.MAX_SIZE, null, false));
                for (ScenarioRunSummary r : result.items()) {
                    rows.add(asList(r.id(), r.scenarioName(), r.runMode(), r.runByName(), r.impactScore(),
                            r.riskLevel(), r.summary(), r.durationMs(), r.createdAt()));
                }
                if (page >= result.totalPages()) {
                    break;
                }
            }
            return null;
        });
        return rows;
    }

    /** Like List.of but allows nulls (empty CSV cells). */
    private static List<Object> asList(Object... values) {
        List<Object> list = new ArrayList<>(values.length);
        for (Object v : values) {
            list.add(v);
        }
        return list;
    }
}
