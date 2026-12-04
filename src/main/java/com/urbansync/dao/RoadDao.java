package com.urbansync.dao;

import com.urbansync.dto.Filters.RoadFilter;
import com.urbansync.model.Records.TrafficReading;
import com.urbansync.model.Road;
import com.urbansync.model.RoadEnums;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Persistence for {@code roads} and {@code traffic_readings}. */
public class RoadDao implements EntityDao<Road> {

    private static final String SELECT = """
            SELECT r.id, r.code, r.name, r.road_type, r.from_zone_id, r.to_zone_id,
                   fz.name AS from_zone_name, tz.name AS to_zone_name, r.lanes, r.capacity_vph,
                   r.current_volume_vph, r.avg_speed_kmph, r.speed_limit_kmph, r.status, r.status_reason, r.updated_at
            FROM roads r
            JOIN city_zones fz ON fz.id = r.from_zone_id
            JOIN city_zones tz ON tz.id = r.to_zone_id
            """;

    public List<Road> search(Connection c, RoadFilter f) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (f.q() != null) {
            sql.append(" AND (r.name LIKE ? OR r.code LIKE ?)");
            String like = Jdbc.likePattern(f.q());
            params.add(like);
            params.add(like);
        }
        if (f.zoneId() != null) {
            sql.append(" AND (r.from_zone_id = ? OR r.to_zone_id = ?)");
            params.add(f.zoneId());
            params.add(f.zoneId());
        }
        if (f.status() != null) {
            sql.append(" AND r.status = ?");
            params.add(f.status());
        }
        sql.append(" ORDER BY r.code");
        return Jdbc.query(c, sql.toString(), RoadDao::map, params.toArray());
    }

    public List<Road> findAll(Connection c) throws SQLException {
        return Jdbc.query(c, SELECT + " ORDER BY r.code", RoadDao::map);
    }

    @Override
    public Optional<Road> findById(Connection c, long id) throws SQLException {
        return Jdbc.queryOne(c, SELECT + " WHERE r.id = ?", RoadDao::map, id);
    }

    /** Locks the road row for the rest of the transaction (concurrent traffic updates queue up). */
    public Optional<Road> findByIdForUpdate(Connection c, long id) throws SQLException {
        if (Jdbc.queryOne(c, "SELECT id FROM roads WHERE id = ? FOR UPDATE", rs -> rs.getLong(1), id).isEmpty()) {
            return Optional.empty();
        }
        return findById(c, id);
    }

    public boolean codeExists(Connection c, String code, long excludeId) throws SQLException {
        return Jdbc.queryLong(c, "SELECT COUNT(*) FROM roads WHERE code = ? AND id <> ?", code, excludeId) > 0;
    }

    @Override
    public long insert(Connection c, Road r) throws SQLException {
        return Jdbc.insert(c, """
                INSERT INTO roads (code, name, road_type, from_zone_id, to_zone_id, lanes, capacity_vph,
                                   current_volume_vph, avg_speed_kmph, speed_limit_kmph, status, status_reason)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, r.getCode(), r.getName(), r.getRoadType(), r.getFromZoneId(), r.getToZoneId(), r.getLanes(),
                r.getCapacityVph(), r.getCurrentVolumeVph(), r.getAvgSpeedKmph(), r.getSpeedLimitKmph(),
                r.getStatus(), r.getStatusReason());
    }

    public void updateDetails(Connection c, Road r) throws SQLException {
        Jdbc.update(c, """
                UPDATE roads SET code = ?, name = ?, road_type = ?, from_zone_id = ?, to_zone_id = ?, lanes = ?,
                                 capacity_vph = ?, speed_limit_kmph = ?
                WHERE id = ?
                """, r.getCode(), r.getName(), r.getRoadType(), r.getFromZoneId(), r.getToZoneId(), r.getLanes(),
                r.getCapacityVph(), r.getSpeedLimitKmph(), r.getId());
    }

    public void updateTraffic(Connection c, long id, int volume, double speed, RoadEnums.Status status,
                              String reason) throws SQLException {
        Jdbc.update(c, """
                UPDATE roads SET current_volume_vph = ?, avg_speed_kmph = ?, status = ?, status_reason = ?
                WHERE id = ?
                """, volume, speed, status, reason, id);
    }

    // ----- traffic readings -------------------------------------------------------------

    public void insertReading(Connection c, long roadId, int volume, double speed, RoadEnums.Status status,
                              String note, Long recordedBy) throws SQLException {
        Jdbc.update(c, """
                INSERT INTO traffic_readings (road_id, volume_vph, avg_speed_kmph, road_status, note, recorded_by)
                VALUES (?, ?, ?, ?, ?, ?)
                """, roadId, volume, speed, status, note, recordedBy);
    }

    public List<TrafficReading> recentReadings(Connection c, long roadId, int limit) throws SQLException {
        return Jdbc.query(c, """
                SELECT tr.id, tr.road_id, tr.volume_vph, tr.avg_speed_kmph, tr.road_status, tr.note,
                       u.full_name AS recorded_by_name, tr.recorded_at
                FROM traffic_readings tr
                LEFT JOIN users u ON u.id = tr.recorded_by
                WHERE tr.road_id = ?
                ORDER BY tr.recorded_at DESC, tr.id DESC
                LIMIT ?
                """, rs -> new TrafficReading(rs.getLong("id"), rs.getLong("road_id"), rs.getInt("volume_vph"),
                        rs.getDouble("avg_speed_kmph"), Jdbc.enumValue(rs, "road_status", RoadEnums.Status.class),
                        rs.getString("note"), rs.getString("recorded_by_name"), Jdbc.instant(rs, "recorded_at")),
                roadId, limit);
    }

    /**
     * Average volume/effective-capacity ratio per day (open and restricted roads), optionally
     * for one road. Days without readings are absent; the service fills the gaps.
     */
    public Map<LocalDate, Double> dailyAverageRatio(Connection c, Instant since, Long roadId) throws SQLException {
        String sql = """
                SELECT DATE(tr.recorded_at) AS day,
                       AVG(tr.volume_vph / (r.capacity_vph * CASE tr.road_status WHEN 'RESTRICTED' THEN 0.6 ELSE 1 END)) AS ratio
                FROM traffic_readings tr
                JOIN roads r ON r.id = tr.road_id
                WHERE tr.recorded_at >= ? AND tr.road_status <> 'CLOSED'
                """ + (roadId == null ? "" : " AND tr.road_id = ?") + """
                 GROUP BY DATE(tr.recorded_at)
                 ORDER BY day
                """;
        Object[] params = roadId == null ? new Object[]{since} : new Object[]{since, roadId};
        Map<LocalDate, Double> result = new LinkedHashMap<>();
        for (Object[] row : Jdbc.query(c, sql, rs -> new Object[]{rs.getDate("day").toLocalDate(),
                rs.getDouble("ratio")}, params)) {
            result.put((LocalDate) row[0], (Double) row[1]);
        }
        return result;
    }

    static Road map(ResultSet rs) throws SQLException {
        Road r = new Road();
        r.setId(rs.getLong("id"));
        r.setCode(rs.getString("code"));
        r.setName(rs.getString("name"));
        r.setRoadType(Jdbc.enumValue(rs, "road_type", RoadEnums.Type.class));
        r.setFromZoneId(rs.getLong("from_zone_id"));
        r.setToZoneId(rs.getLong("to_zone_id"));
        r.setFromZoneName(rs.getString("from_zone_name"));
        r.setToZoneName(rs.getString("to_zone_name"));
        r.setLanes(rs.getInt("lanes"));
        r.setCapacityVph(rs.getInt("capacity_vph"));
        r.setCurrentVolumeVph(rs.getInt("current_volume_vph"));
        r.setAvgSpeedKmph(rs.getDouble("avg_speed_kmph"));
        r.setSpeedLimitKmph(rs.getInt("speed_limit_kmph"));
        r.setStatus(Jdbc.enumValue(rs, "status", RoadEnums.Status.class));
        r.setStatusReason(rs.getString("status_reason"));
        r.setUpdatedAt(Jdbc.instant(rs, "updated_at"));
        return r;
    }
}
