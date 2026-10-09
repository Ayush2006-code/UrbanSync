package com.urbansync.service;

import com.urbansync.dao.TransactionManager;
import com.urbansync.model.Incident;
import com.urbansync.model.Resource;
import com.urbansync.model.ResourceStatus;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only data for the Digital Twin view. Viewing or filtering the twin never changes
 * any operational record: this service only reads, on a read-only connection.
 */
public class DigitalTwinService {

    /** Size of the schematic canvas the zone grid coordinates refer to. */
    public static final int CANVAS_WIDTH = 100;
    public static final int CANVAS_HEIGHT = 76;

    private final DashboardService dashboard;
    private final AlertService alerts;
    private final TransactionManager tx;

    public DigitalTwinService(DashboardService dashboard, AlertService alerts, TransactionManager tx) {
        this.dashboard = dashboard;
        this.alerts = alerts;
        this.tx = tx;
    }

    public Map<String, Object> twin(SessionUser user) {
        AccessPolicy.require(user, Permission.TWIN_VIEW);
        return tx.read(c -> {
            DashboardService.CityState s = dashboard.loadState(c);
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("cityName", s.settings().cityName());
            json.put("illustrative", true);
            json.put("notice", "Schematic layout: zone positions and road lines are illustrative and not "
                    + "geographically accurate. All statuses come from live application data.");
            json.put("canvas", Map.of("width", CANVAS_WIDTH, "height", CANVAS_HEIGHT));
            json.put("health", dashboard.cityHealth(s));
            json.put("zones", dashboard.zoneStatus(s));
            json.put("roads", s.roads());
            json.put("incidents", s.active().stream().map(DigitalTwinService::incidentView).toList());
            json.put("resources", s.resources().stream().map(DigitalTwinService::resourceView).toList());
            json.put("alerts", alerts.list(c, user, 30));
            return json;
        });
    }

    private static Map<String, Object> incidentView(Incident i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("referenceCode", i.getReferenceCode());
        m.put("title", i.getTitle());
        m.put("category", i.getCategory());
        m.put("severity", i.getSeverity());
        m.put("status", i.getStatus());
        m.put("zoneId", i.getZoneId());
        m.put("roadId", i.getRoadId());
        m.put("activeAssignments", i.getActiveAssignments());
        m.put("createdAt", i.getCreatedAt());
        return m;
    }

    private static Map<String, Object> resourceView(Resource r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("code", r.getCode());
        m.put("name", r.getName());
        m.put("resourceType", r.getResourceType());
        m.put("status", r.getStatus());
        m.put("homeZoneId", r.getHomeZoneId());
        // Assigned units are shown at their incident's zone.
        m.put("locationZoneId", r.getStatus() == ResourceStatus.ASSIGNED && r.getCurrentIncidentZoneId() != null
                ? r.getCurrentIncidentZoneId() : r.getHomeZoneId());
        m.put("currentIncidentRef", r.getCurrentIncidentRef());
        return m;
    }

    static List<String> layers() {
        return List.of("zones", "traffic", "incidents", "resources", "alerts");
    }
}
