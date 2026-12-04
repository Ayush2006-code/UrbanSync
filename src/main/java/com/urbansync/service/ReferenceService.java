package com.urbansync.service;

import com.urbansync.dao.RoadDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.ZoneDao;
import com.urbansync.model.AlertEnums;
import com.urbansync.model.ComplaintEnums;
import com.urbansync.model.IncidentCategory;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ResourceType;
import com.urbansync.model.Role;
import com.urbansync.model.RoadEnums;
import com.urbansync.model.Severity;
import com.urbansync.model.TrafficLevel;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reference data for forms and filters (zones, roads, and every enum's allowed values),
 * so the frontend never hard-codes lists that could drift from the server.
 */
public class ReferenceService {

    private final ZoneDao zones;
    private final RoadDao roads;
    private final TransactionManager tx;

    public ReferenceService(ZoneDao zones, RoadDao roads, TransactionManager tx) {
        this.zones = zones;
        this.roads = roads;
        this.tx = tx;
    }

    public Map<String, Object> reference(SessionUser user) {
        AccessPolicy.require(user, Permission.PUBLIC_INFO_VIEW);
        return tx.read(c -> {
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("zones", zones.findAll(c).stream().map(z -> Map.of("id", z.getId(), "code", z.getCode(),
                    "name", z.getName())).toList());
            json.put("roads", roads.findAll(c).stream().map(r -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", r.getId());
                m.put("code", r.getCode());
                m.put("name", r.getName());
                m.put("fromZoneId", r.getFromZoneId());
                m.put("toZoneId", r.getToZoneId());
                m.put("lanes", r.getLanes());
                m.put("status", r.getStatus());
                return m;
            }).toList());
            Map<String, Object> enums = new LinkedHashMap<>();
            enums.put("severity", List.of(Severity.values()));
            enums.put("incidentStatus", List.of(IncidentStatus.values()));
            enums.put("incidentCategory", List.of(IncidentCategory.values()));
            enums.put("resourceType", List.of(ResourceType.values()));
            enums.put("resourceStatus", List.of(ResourceStatus.values()));
            enums.put("roadType", List.of(RoadEnums.Type.values()));
            enums.put("roadStatus", List.of(RoadEnums.Status.values()));
            enums.put("trafficLevel", List.of(TrafficLevel.values()));
            enums.put("complaintCategory", List.of(ComplaintEnums.Category.values()));
            enums.put("complaintStatus", List.of(ComplaintEnums.Status.values()));
            enums.put("complaintPriority", List.of(ComplaintEnums.Priority.values()));
            enums.put("alertSeverity", List.of(AlertEnums.Severity.values()));
            enums.put("alertAudience", List.of(AlertEnums.Audience.values()));
            enums.put("role", List.of(Role.values()));
            json.put("enums", enums);
            return json;
        });
    }
}
