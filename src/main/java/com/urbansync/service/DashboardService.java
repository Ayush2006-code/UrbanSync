package com.urbansync.service;

import com.urbansync.analytics.CityHealthCalculator;
import com.urbansync.analytics.CityHealthCalculator.HealthInputs;
import com.urbansync.analytics.CityHealthCalculator.HealthScore;
import com.urbansync.analytics.ReadinessCalculator;
import com.urbansync.dao.ComplaintDao;
import com.urbansync.dao.IncidentDao;
import com.urbansync.dao.ResourceDao;
import com.urbansync.dao.RoadDao;
import com.urbansync.dao.ScenarioDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.ZoneDao;
import com.urbansync.dto.PageRequest;
import com.urbansync.model.Alert;
import com.urbansync.model.AlertEnums;
import com.urbansync.model.Incident;
import com.urbansync.model.Resource;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.Road;
import com.urbansync.model.RoadEnums;
import com.urbansync.model.Severity;
import com.urbansync.model.TrafficLevel;
import com.urbansync.model.Zone;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * City overview metrics. Every number is calculated from database records at request
 * time — nothing is randomised or invented.
 */
public class DashboardService {

    private final ZoneDao zones;
    private final RoadDao roads;
    private final ResourceDao resources;
    private final IncidentDao incidents;
    private final ComplaintDao complaints;
    private final ScenarioDao scenarios;
    private final AlertService alerts;
    private final ActivityService activity;
    private final SettingsService settings;
    private final TransactionManager tx;
    private final Clock clock;

    public DashboardService(ZoneDao zones, RoadDao roads, ResourceDao resources, IncidentDao incidents,
                            ComplaintDao complaints, ScenarioDao scenarios, AlertService alerts,
                            ActivityService activity, SettingsService settings, TransactionManager tx, Clock clock) {
        this.zones = zones;
        this.roads = roads;
        this.resources = resources;
        this.incidents = incidents;
        this.complaints = complaints;
        this.scenarios = scenarios;
        this.alerts = alerts;
        this.activity = activity;
        this.settings = settings;
        this.tx = tx;
        this.clock = clock;
    }

    /** Raw operational state used by the dashboard and the digital twin. */
    record CityState(List<Zone> zones, List<Road> roads, List<Resource> resources, List<Incident> active,
                     long openComplaints, long overdueComplaints, Map<Long, Long> openComplaintsByZone,
                     SettingsService.Settings settings) {
    }

    CityState loadState(Connection c) throws SQLException {
        SettingsService.Settings st = settings.load(c);
        Instant overdueBefore = clock.instant().minusSeconds(st.complaintOverdueDays() * 86_400L);
        return new CityState(zones.findAll(c), roads.findAll(c), resources.findAll(c), incidents.findActive(c),
                complaints.countOpen(c), complaints.countOpenOlderThan(c, overdueBefore), complaints.countOpenByZone(c), st);
    }

    static int weightedIncidents(List<Incident> incidents) {
        return incidents.stream().mapToInt(i -> i.getSeverity().healthWeight()).sum();
    }

    static Double averageRatio(List<Road> roads) {
        List<Road> open = roads.stream().filter(r -> r.getStatus() != RoadEnums.Status.CLOSED).toList();
        return open.isEmpty() ? null : open.stream().mapToDouble(Road::congestionRatio).average().orElse(0);
    }

    static TrafficLevel worstLevel(List<Road> roads) {
        return roads.stream().filter(r -> r.getStatus() != RoadEnums.Status.CLOSED).map(Road::trafficLevel)
                .max(Comparator.naturalOrder()).orElse(TrafficLevel.FREE);
    }

    HealthScore cityHealth(CityState s) {
        long population = s.zones().stream().mapToLong(Zone::getPopulation).sum();
        int closed = (int) s.roads().stream().filter(r -> r.getStatus() == RoadEnums.Status.CLOSED).count();
        int available = (int) s.resources().stream().filter(Resource::isAvailable).count();
        return CityHealthCalculator.calculate(new HealthInputs(population, weightedIncidents(s.active()),
                averageRatio(s.roads()), closed, available, s.resources().size(), s.openComplaints(),
                s.overdueComplaints()));
    }

    /** Per-zone status: health score, incidents, traffic, resources and complaints. */
    List<Map<String, Object>> zoneStatus(CityState s) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Zone z : s.zones()) {
            List<Incident> zoneIncidents = s.active().stream().filter(i -> i.getZoneId() == z.getId()).toList();
            List<Road> zoneRoads = s.roads().stream().filter(r -> r.touchesZone(z.getId())).toList();
            List<Resource> zoneResources = s.resources().stream()
                    .filter(r -> r.getHomeZoneId() == z.getId()).toList();
            int closed = (int) zoneRoads.stream().filter(r -> r.getStatus() == RoadEnums.Status.CLOSED).count();
            int available = (int) zoneResources.stream().filter(Resource::isAvailable).count();
            long open = s.openComplaintsByZone().getOrDefault(z.getId(), 0L);
            HealthScore health = CityHealthCalculator.calculate(new HealthInputs(z.getPopulation(),
                    weightedIncidents(zoneIncidents), averageRatio(zoneRoads), closed, available, zoneResources.size(),
                    open, 0));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("zone", z);
            row.put("health", health);
            row.put("activeIncidents", zoneIncidents.size());
            row.put("criticalIncidents", zoneIncidents.stream().filter(i -> i.getSeverity() == Severity.CRITICAL).count());
            Double avg = averageRatio(zoneRoads);
            row.put("averageCongestion", avg == null ? null : Math.round(avg * 1000) / 1000.0);
            row.put("worstTraffic", worstLevel(zoneRoads));
            row.put("closedRoads", closed);
            row.put("resourcesAvailable", available);
            row.put("resourcesTotal", zoneResources.size());
            row.put("openComplaints", open);
            list.add(row);
        }
        return list;
    }

    public Map<String, Object> summary(SessionUser user, int days) {
        AccessPolicy.require(user, Permission.DASHBOARD_VIEW);
        return tx.read(c -> {
            CityState s = loadState(c);
            Instant now = clock.instant();
            Instant since = now.minusSeconds(days * 86_400L);
            var readiness = ReadinessCalculator.calculate(s.resources(), s.settings().readinessTargetPct());

            Map<String, Object> kpis = new LinkedHashMap<>();
            kpis.put("activeIncidents", s.active().size());
            kpis.put("criticalIncidents", s.active().stream().filter(i -> i.getSeverity() == Severity.CRITICAL).count());
            kpis.put("awaitingDispatch", s.active().stream().filter(i -> i.getStatus().isAwaitingDispatch()).count());
            kpis.put("openComplaints", s.openComplaints());
            kpis.put("overdueComplaints", s.overdueComplaints());
            kpis.put("resourcesAvailable", readiness.available());
            kpis.put("resourcesTotal", readiness.total());
            kpis.put("readinessPct", readiness.readinessPct());
            kpis.put("readinessTargetPct", readiness.targetPct());
            Double avg = averageRatio(s.roads());
            kpis.put("averageCongestionPct", avg == null ? null : Math.round(avg * 1000) / 10.0);
            kpis.put("severeRoads", s.roads().stream().filter(r -> r.trafficLevel() == TrafficLevel.SEVERE).count());
            kpis.put("closedRoads", s.roads().stream().filter(r -> r.getStatus() == RoadEnums.Status.CLOSED).count());
            kpis.put("population", s.zones().stream().mapToLong(Zone::getPopulation).sum());

            Map<String, Object> trends = new LinkedHashMap<>();
            trends.put("incidentsCreated", fillDaily(incidents.dailyCreated(c, since), days, 0));
            trends.put("incidentsResolved", fillDaily(incidents.dailyResolved(c, since), days, 0));
            trends.put("complaintsCreated", fillDaily(complaints.dailyCreated(c, since), days, 0));
            Map<LocalDate, Double> traffic = roads.dailyAverageRatio(c, since, null);
            Map<LocalDate, Double> trafficPct = new LinkedHashMap<>();
            traffic.forEach((d, v) -> trafficPct.put(d, Math.round(v * 1000) / 10.0));
            trends.put("trafficCongestionPct", fillDaily(trafficPct, days, null));

            List<Alert> criticalAlerts = alerts.list(c, user, 20).stream()
                    .filter(a -> a.getSeverity() != AlertEnums.Severity.INFO).limit(5).toList();

            Map<String, Object> json = new LinkedHashMap<>();
            json.put("cityName", s.settings().cityName());
            json.put("generatedAt", now);
            json.put("rangeDays", days);
            json.put("health", cityHealth(s));
            json.put("kpis", kpis);
            json.put("zones", zoneStatus(s));
            json.put("trafficByLevel", countByLevel(s.roads()));
            json.put("incidentsBySeverity", incidents.countActiveBySeverity(c));
            json.put("complaintsByCategory", complaints.countOpenByCategory(c));
            json.put("readiness", readiness);
            json.put("trends", trends);
            json.put("criticalAlerts", criticalAlerts);
            json.put("priorityQueue", IncidentTriage.rank(s.active(), IncidentTriage.AWAITING_DISPATCH, now)
                    .stream().limit(5).toList());
            json.put("recentActivity", activity.recent(c, user, 8).items());
            json.put("recentSimulations", scenarios.runs(c, null, PageRequest.of(1, 5)).items());
            return json;
        });
    }

    /** Public city information for every signed-in user (no incident details, no personal data). */
    public Map<String, Object> publicInfo(SessionUser user) {
        AccessPolicy.require(user, Permission.PUBLIC_INFO_VIEW);
        return tx.read(c -> {
            CityState s = loadState(c);
            List<Map<String, Object>> zoneRows = new ArrayList<>();
            for (Zone z : s.zones()) {
                List<Road> zoneRoads = s.roads().stream().filter(r -> r.touchesZone(z.getId())).toList();
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", z.getId());
                row.put("name", z.getName());
                row.put("code", z.getCode());
                row.put("zoneType", z.getZoneType());
                row.put("population", z.getPopulation());
                row.put("traffic", worstLevel(zoneRoads));
                row.put("activeIncidents", s.active().stream().filter(i -> i.getZoneId() == z.getId()).count());
                row.put("grid", Map.of("x", z.getGridX(), "y", z.getGridY(), "w", z.getGridW(), "h", z.getGridH()));
                zoneRows.add(row);
            }
            List<Map<String, Object>> disruptions = s.roads().stream()
                    .filter(r -> r.getStatus() != RoadEnums.Status.OPEN)
                    .map(r -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("name", r.getName());
                        m.put("status", r.getStatus());
                        m.put("reason", r.getStatusReason());
                        m.put("zones", Objects.equals(r.getFromZoneId(), r.getToZoneId()) ? r.getFromZoneName()
                                : r.getFromZoneName() + " – " + r.getToZoneName());
                        return m;
                    }).toList();
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("cityName", s.settings().cityName());
            json.put("generatedAt", clock.instant());
            json.put("zones", zoneRows);
            json.put("roadDisruptions", disruptions);
            json.put("congestedRoads", s.roads().stream().filter(r -> r.trafficLevel().isCongested())
                    .map(r -> Map.of("name", r.getName(), "level", r.trafficLevel())).toList());
            json.put("alerts", alerts.list(c, user, 10));
            json.put("activeIncidentTotal", s.active().size());
            json.put("resourcesOnDuty", s.resources().stream()
                    .filter(r -> r.getStatus() == ResourceStatus.AVAILABLE || r.getStatus() == ResourceStatus.ASSIGNED).count());
            return json;
        });
    }

    static Map<TrafficLevel, Long> countByLevel(List<Road> roads) {
        Map<TrafficLevel, Long> counts = new LinkedHashMap<>();
        for (TrafficLevel l : TrafficLevel.values()) {
            counts.put(l, 0L);
        }
        roads.forEach(r -> counts.merge(r.trafficLevel(), 1L, Long::sum));
        return counts;
    }

    /** Turns sparse per-day values into a continuous series ({@code missing} for days without records). */
    List<Map<String, Object>> fillDaily(Map<LocalDate, ? extends Number> data, int days, Number missing) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.systemDefault()));
        List<Map<String, Object>> series = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            Number v = data.get(d);
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", d);
            point.put("value", v == null ? missing : v);
            series.add(point);
        }
        return series;
    }
}
