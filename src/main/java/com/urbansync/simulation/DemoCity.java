package com.urbansync.simulation;

import com.urbansync.model.IncidentCategory;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ResourceType;
import com.urbansync.model.RoadEnums;
import com.urbansync.model.Severity;
import com.urbansync.model.ZoneType;
import com.urbansync.simulation.CitySnapshot.IncidentState;
import com.urbansync.simulation.CitySnapshot.ResourceState;
import com.urbansync.simulation.CitySnapshot.RoadState;
import com.urbansync.simulation.CitySnapshot.ZoneState;

import java.time.Instant;
import java.util.List;

/**
 * An in-memory snapshot that mirrors {@code database/03_seed_data.sql} (the fictional city
 * "Nova Meridian"). It lets the simulation engine be demonstrated and unit-tested without a
 * database. If you change the seed data, update this class to match.
 */
public final class DemoCity {

    private DemoCity() {
    }

    private static ZoneState zone(long id, String code, String name, ZoneType type, int pop, double area, int cf,
                                  int drainage, int power, double storage, double demand, int x, int y) {
        return new ZoneState(id, code, name, type, pop, area, cf, drainage, power, storage, demand, x + 14.0, y + 10.5);
    }

    private static RoadState road(long id, String code, String name, RoadEnums.Type type, long from, long to,
                                  int lanes, int cap, int vol, RoadEnums.Status status) {
        return new RoadState(id, code, name, type, from, to, lanes, cap, vol, status);
    }

    public static CitySnapshot snapshot() {
        List<ZoneState> zones = List.of(
                zone(1, "Z01", "Riverside", ZoneType.RESIDENTIAL, 142000, 18.40, 6, 42, 55, 24, 26.5, 3, 2),
                zone(2, "Z02", "University Quarter", ZoneType.MIXED, 61000, 9.80, 5, 70, 78, 14, 12.0, 36, 2),
                zone(3, "Z03", "Eastport Industrial", ZoneType.INDUSTRIAL, 38000, 22.60, 9, 58, 82, 40, 31.0, 69, 2),
                zone(4, "Z04", "Hillcrest", ZoneType.RESIDENTIAL, 97000, 15.10, 4, 74, 48, 22, 18.2, 3, 27),
                zone(5, "Z05", "Central Business District", ZoneType.COMMERCIAL, 85000, 7.30, 12, 61, 88, 15, 21.5, 36, 27),
                zone(6, "Z06", "Harbourfront", ZoneType.MIXED, 54000, 11.20, 7, 35, 64, 8, 11.8, 69, 27),
                zone(7, "Z07", "Sunnyvale South", ZoneType.RESIDENTIAL, 118000, 20.50, 5, 52, 40, 20, 22.0, 3, 52),
                zone(8, "Z08", "Civic Centre", ZoneType.CIVIC, 23000, 5.40, 14, 80, 92, 6, 5.6, 36, 52),
                zone(9, "Z09", "Greenfield Tech Park", ZoneType.COMMERCIAL, 46000, 12.90, 3, 85, 90, 12, 9.4, 69, 52));

        RoadEnums.Type A = RoadEnums.Type.ARTERIAL;
        RoadEnums.Type C = RoadEnums.Type.COLLECTOR;
        RoadEnums.Type H = RoadEnums.Type.HIGHWAY;
        RoadEnums.Type L = RoadEnums.Type.LOCAL;
        RoadEnums.Status OPEN = RoadEnums.Status.OPEN;
        List<RoadState> roads = List.of(
                road(1, "R01", "Ring Road North", A, 1, 2, 4, 3600, 2300, OPEN),
                road(2, "R02", "Ring Road East", A, 2, 3, 4, 3600, 2050, OPEN),
                road(3, "R03", "Meridian Avenue", A, 2, 5, 6, 5400, 4860, OPEN),
                road(4, "R04", "Harbour Link", A, 5, 6, 4, 3600, 2950, OPEN),
                road(5, "R05", "Riverside Drive", C, 1, 4, 2, 1600, 690, OPEN),
                road(6, "R06", "Hillcrest Boulevard", A, 4, 5, 4, 3200, 2650, OPEN),
                road(7, "R07", "Civic Way", A, 5, 8, 4, 3600, 2100, OPEN),
                road(8, "R08", "Southern Expressway", H, 7, 8, 6, 6000, 3300, OPEN),
                road(9, "R09", "Tech Park Expressway", H, 8, 9, 6, 6000, 2700, OPEN),
                road(10, "R10", "Industrial Corridor", H, 3, 6, 6, 5800, 4120, OPEN),
                road(11, "R11", "Sunnyvale Road", C, 4, 7, 2, 1600, 1180, OPEN),
                road(12, "R12", "Port Access Road", C, 6, 9, 3, 2400, 1250, RoadEnums.Status.RESTRICTED),
                road(13, "R13", "Market Street", L, 5, 5, 2, 1200, 1050, OPEN),
                road(14, "R14", "Campus Loop", L, 2, 2, 2, 1000, 420, OPEN),
                road(15, "R15", "Dockside Lane", L, 6, 6, 2, 900, 380, OPEN),
                road(16, "R16", "Riverside Promenade", L, 1, 1, 2, 900, 0, RoadEnums.Status.CLOSED));

        List<IncidentState> incidents = List.of(
                new IncidentState(1, "INC-00001", Severity.CRITICAL, IncidentCategory.FIRE, IncidentStatus.IN_PROGRESS, 5, 13L),
                new IncidentState(2, "INC-00002", Severity.HIGH, IncidentCategory.FLOOD, IncidentStatus.ACKNOWLEDGED, 6, 4L),
                new IncidentState(3, "INC-00003", Severity.HIGH, IncidentCategory.ACCIDENT, IncidentStatus.DISPATCHED, 4, 6L),
                new IncidentState(4, "INC-00004", Severity.HIGH, IncidentCategory.WATER, IncidentStatus.IN_PROGRESS, 1, null),
                new IncidentState(5, "INC-00005", Severity.MEDIUM, IncidentCategory.CRIME, IncidentStatus.DISPATCHED, 2, null),
                new IncidentState(6, "INC-00006", Severity.HIGH, IncidentCategory.POWER, IncidentStatus.REPORTED, 7, null),
                new IncidentState(7, "INC-00007", Severity.CRITICAL, IncidentCategory.MEDICAL, IncidentStatus.REPORTED, 8, null),
                new IncidentState(8, "INC-00008", Severity.MEDIUM, IncidentCategory.INFRASTRUCTURE, IncidentStatus.ACKNOWLEDGED, 7, 8L),
                new IncidentState(9, "INC-00009", Severity.LOW, IncidentCategory.INFRASTRUCTURE, IncidentStatus.REPORTED, 6, 12L),
                new IncidentState(10, "INC-00010", Severity.MEDIUM, IncidentCategory.OTHER, IncidentStatus.ACKNOWLEDGED, 3, null));

        ResourceStatus AV = ResourceStatus.AVAILABLE;
        ResourceStatus AS = ResourceStatus.ASSIGNED;
        ResourceStatus MT = ResourceStatus.MAINTENANCE;
        // Assigned units are located in their incident's zone.
        List<ResourceState> resources = List.of(
                new ResourceState(1, "AMB-01", ResourceType.AMBULANCE, AS, 5),
                new ResourceState(2, "AMB-02", ResourceType.AMBULANCE, AV, 1),
                new ResourceState(3, "AMB-03", ResourceType.AMBULANCE, AS, 4),
                new ResourceState(4, "AMB-04", ResourceType.AMBULANCE, AV, 7),
                new ResourceState(5, "AMB-05", ResourceType.AMBULANCE, MT, 8),
                new ResourceState(6, "AMB-06", ResourceType.AMBULANCE, AV, 9),
                new ResourceState(7, "FIR-01", ResourceType.FIRE_ENGINE, AS, 5),
                new ResourceState(8, "FIR-02", ResourceType.FIRE_ENGINE, AS, 5),
                new ResourceState(9, "FIR-03", ResourceType.FIRE_ENGINE, AV, 1),
                new ResourceState(10, "FIR-04", ResourceType.FIRE_ENGINE, AV, 7),
                new ResourceState(11, "FIR-05", ResourceType.FIRE_ENGINE, AV, 6),
                new ResourceState(12, "POL-01", ResourceType.POLICE_UNIT, AV, 5),
                new ResourceState(13, "POL-02", ResourceType.POLICE_UNIT, AS, 4),
                new ResourceState(14, "POL-03", ResourceType.POLICE_UNIT, AV, 1),
                new ResourceState(15, "POL-04", ResourceType.POLICE_UNIT, AV, 6),
                new ResourceState(16, "POL-05", ResourceType.POLICE_UNIT, AS, 2),
                new ResourceState(17, "POL-06", ResourceType.POLICE_UNIT, ResourceStatus.OFFLINE, 8),
                new ResourceState(18, "UTL-01", ResourceType.UTILITY_TEAM, AS, 1),
                new ResourceState(19, "UTL-02", ResourceType.UTILITY_TEAM, AV, 7),
                new ResourceState(20, "UTL-03", ResourceType.UTILITY_TEAM, AV, 3),
                new ResourceState(21, "UTL-04", ResourceType.UTILITY_TEAM, MT, 6),
                new ResourceState(22, "UTL-05", ResourceType.UTILITY_TEAM, AV, 9),
                new ResourceState(23, "ESU-01", ResourceType.EMERGENCY_SUPPORT, AV, 8),
                new ResourceState(24, "ESU-02", ResourceType.EMERGENCY_SUPPORT, AV, 4),
                new ResourceState(25, "ESU-03", ResourceType.EMERGENCY_SUPPORT, AV, 6));

        return new CitySnapshot(zones, roads, incidents, resources, 8, 12, Instant.parse("2026-01-01T00:00:00Z"));
    }
}
