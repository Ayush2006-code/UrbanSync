package com.urbansync.service;

import com.urbansync.dao.AlertDao;
import com.urbansync.dao.RoadDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.ZoneDao;
import com.urbansync.dto.Filters.RoadFilter;
import com.urbansync.exception.NotFoundException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.AlertEnums;
import com.urbansync.model.Road;
import com.urbansync.model.RoadEnums;
import com.urbansync.model.TrafficLevel;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Input;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Roads, traffic readings, traffic alerts and trends. */
public class TrafficService {

    private final RoadDao roads;
    private final ZoneDao zones;
    private final AlertDao alertDao;
    private final AlertService alerts;
    private final SettingsService settings;
    private final ActivityService activity;
    private final TransactionManager tx;
    private final Clock clock;

    public TrafficService(RoadDao roads, ZoneDao zones, AlertDao alertDao, AlertService alerts,
                          SettingsService settings, ActivityService activity, TransactionManager tx, Clock clock) {
        this.roads = roads;
        this.zones = zones;
        this.alertDao = alertDao;
        this.alerts = alerts;
        this.settings = settings;
        this.activity = activity;
        this.tx = tx;
        this.clock = clock;
    }

    public List<Road> list(SessionUser user, RoadFilter filter) {
        AccessPolicy.require(user, Permission.TRAFFIC_VIEW);
        List<Road> list = tx.read(c -> roads.search(c, filter));
        if (filter.level() == null) {
            return list;
        }
        return list.stream().filter(r -> r.trafficLevel() == filter.level()).toList();
    }

    /** Counts per traffic level plus average congestion of open roads. */
    public Map<String, Object> summary(List<Road> list) {
        Map<TrafficLevel, Long> counts = new EnumMap<>(TrafficLevel.class);
        for (TrafficLevel l : TrafficLevel.values()) {
            counts.put(l, 0L);
        }
        list.forEach(r -> counts.merge(r.trafficLevel(), 1L, Long::sum));
        double avg = list.stream().filter(r -> r.getStatus() != RoadEnums.Status.CLOSED)
                .mapToDouble(Road::congestionRatio).average().orElse(0);
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("byLevel", counts);
        json.put("averageRatio", Math.round(avg * 1000) / 1000.0);
        json.put("roads", list.size());
        json.put("thresholds", Map.of("MODERATE", TrafficLevel.MODERATE_FROM, "HEAVY", TrafficLevel.HEAVY_FROM,
                "SEVERE", TrafficLevel.SEVERE_FROM));
        return json;
    }

    public Map<String, Object> detail(SessionUser user, long roadId) {
        AccessPolicy.require(user, Permission.TRAFFIC_VIEW);
        return tx.read(c -> {
            Road road = roads.findById(c, roadId).orElseThrow(() -> new NotFoundException("Road not found."));
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("road", road);
            json.put("readings", roads.recentReadings(c, roadId, 30));
            json.put("trend", fill(roads.dailyAverageRatio(c, clock.instant().minusSeconds(14 * 86_400L), roadId), 14));
            return json;
        });
    }

    /** City-wide average congestion per day for the last {@code days} days (null where no data). */
    public List<Map<String, Object>> cityTrend(SessionUser user, int days) {
        AccessPolicy.require(user, Permission.TRAFFIC_VIEW);
        return tx.read(c -> cityTrend(c, days));
    }

    List<Map<String, Object>> cityTrend(Connection c, int days) throws SQLException {
        return fill(roads.dailyAverageRatio(c, clock.instant().minusSeconds(days * 86_400L), null), days);
    }

    private List<Map<String, Object>> fill(Map<LocalDate, Double> data, int days) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.systemDefault()));
        List<Map<String, Object>> series = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            Double v = data.get(d);
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", d);
            point.put("value", v == null ? null : Math.round(v * 1000) / 10.0);
            series.add(point);
        }
        return series;
    }

    /**
     * Records a traffic update in one transaction: lock road, update it, store the reading,
     * and raise/clear alerts (staff alert when the ratio crosses the configured threshold,
     * public alert when the road closes, alerts deactivated when it reopens).
     */
    public Road updateTraffic(SessionUser user, long roadId, Input in) {
        AccessPolicy.require(user, Permission.TRAFFIC_UPDATE);
        RoadEnums.Status status = in.enumValue("status", "Status", RoadEnums.Status.class, true);
        Integer volume = in.integer("volumeVph", "Volume", true, 0, 50_000);
        Double speed = in.decimal("avgSpeedKmph", "Average speed", true, 0, 200);
        String reason = in.text("statusReason", "Reason", false, 255);
        String note = in.text("note", "Note", false, 255);
        if (status == RoadEnums.Status.CLOSED && volume != null && volume > 0) {
            in.validator().add("volumeVph", "A closed road carries no traffic; set volume to 0.");
        }
        if (status != null && status != RoadEnums.Status.OPEN && reason == null) {
            in.validator().add("statusReason", "Give a reason when restricting or closing a road.");
        }
        in.validate();
        return tx.inTransaction(c -> {
            Road before = roads.findByIdForUpdate(c, roadId).orElseThrow(() -> new NotFoundException("Road not found."));
            String storedReason = status == RoadEnums.Status.OPEN ? null : reason;
            roads.updateTraffic(c, roadId, volume, speed, status, storedReason);
            roads.insertReading(c, roadId, volume, speed, status, note, user.id());
            Road after = roads.findById(c, roadId).orElseThrow();

            double threshold = settings.load(c).trafficAlertRatio();
            if (status != RoadEnums.Status.CLOSED && after.congestionRatio() >= threshold
                    && before.congestionRatio() < threshold) {
                alerts.raise(c, "Severe congestion on " + after.getName(),
                        String.format("%s is running at %.0f%% of capacity.", after.getName(), after.congestionRatio() * 100),
                        AlertEnums.Severity.WARNING, AlertEnums.Audience.STAFF, after.getFromZoneId(),
                        AlertEnums.Source.TRAFFIC, roadId);
            }
            if (status == RoadEnums.Status.CLOSED && before.getStatus() != RoadEnums.Status.CLOSED) {
                alerts.raise(c, after.getName() + " closed",
                        after.getName() + " is closed: " + storedReason + ". Please use an alternative route.",
                        AlertEnums.Severity.WARNING, AlertEnums.Audience.PUBLIC, after.getFromZoneId(),
                        AlertEnums.Source.TRAFFIC, roadId);
            }
            if (status == RoadEnums.Status.OPEN && before.getStatus() != RoadEnums.Status.OPEN) {
                alertDao.deactivateBySource(c, AlertEnums.Source.TRAFFIC, roadId);
            }
            activity.record(c, user, "TRAFFIC_UPDATED", ActivityService.ROAD, roadId, String.format(
                    "%s %s %d veh/h -> %s %d veh/h (%s)", after.getCode(), before.getStatus(),
                    before.getCurrentVolumeVph(), status, volume, after.trafficLevel()));
            return after;
        });
    }

    public Road createRoad(SessionUser user, Input in) {
        AccessPolicy.require(user, Permission.ROAD_MANAGE);
        Road draft = read(in);
        draft.setStatus(RoadEnums.Status.OPEN);
        return tx.inTransaction(c -> {
            validateReferences(c, draft, 0);
            long id = roads.insert(c, draft);
            roads.insertReading(c, id, 0, draft.getSpeedLimitKmph(), RoadEnums.Status.OPEN, "Road created", user.id());
            activity.record(c, user, "ROAD_CREATED", ActivityService.ROAD, id, draft.getCode() + " " + draft.getName());
            return roads.findById(c, id).orElseThrow();
        });
    }

    public Road updateRoad(SessionUser user, long roadId, Input in) {
        AccessPolicy.require(user, Permission.ROAD_MANAGE);
        Road draft = read(in);
        return tx.inTransaction(c -> {
            roads.findByIdForUpdate(c, roadId).orElseThrow(() -> new NotFoundException("Road not found."));
            validateReferences(c, draft, roadId);
            draft.setId(roadId);
            roads.updateDetails(c, draft);
            activity.record(c, user, "ROAD_UPDATED", ActivityService.ROAD, roadId, draft.getCode() + " details");
            return roads.findById(c, roadId).orElseThrow();
        });
    }

    private static Road read(Input in) {
        Road r = new Road();
        String code = in.text("code", "Code", true, 16);
        if (code != null && !code.matches("[A-Z0-9-]{2,16}")) {
            in.validator().add("code", "Code may contain upper-case letters, digits and dashes (2-16).");
        }
        r.setCode(code);
        r.setName(in.text("name", "Name", true, 120));
        r.setRoadType(in.enumValue("roadType", "Road type", RoadEnums.Type.class, true));
        Long from = in.id("fromZoneId", "From zone", true);
        Long to = in.id("toZoneId", "To zone", true);
        r.setFromZoneId(from == null ? 0 : from);
        r.setToZoneId(to == null ? 0 : to);
        Integer lanes = in.integer("lanes", "Lanes", true, 1, 12);
        r.setLanes(lanes == null ? 0 : lanes);
        Integer capacity = in.integer("capacityVph", "Capacity", true, 100, 20_000);
        r.setCapacityVph(capacity == null ? 0 : capacity);
        Integer limit = in.integer("speedLimitKmph", "Speed limit", true, 10, 140);
        r.setSpeedLimitKmph(limit == null ? 0 : limit);
        in.validate();
        return r;
    }

    private void validateReferences(Connection c, Road r, long excludeId) throws SQLException {
        if (!zones.exists(c, r.getFromZoneId())) {
            throw ValidationException.forField("fromZoneId", "Select a valid zone.");
        }
        if (!zones.exists(c, r.getToZoneId())) {
            throw ValidationException.forField("toZoneId", "Select a valid zone.");
        }
        if (roads.codeExists(c, r.getCode(), excludeId)) {
            throw ValidationException.forField("code", "Another road already uses this code.");
        }
    }
}
