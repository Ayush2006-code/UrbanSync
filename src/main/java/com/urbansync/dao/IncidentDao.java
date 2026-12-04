package com.urbansync.dao;

import com.urbansync.dto.Filters.IncidentFilter;
import com.urbansync.dto.PageRequest;
import com.urbansync.dto.PageResult;
import com.urbansync.model.Incident;
import com.urbansync.model.IncidentCategory;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.Records.IncidentHistoryEntry;
import com.urbansync.model.Severity;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Persistence for {@code incidents} and {@code incident_history}. */
public class IncidentDao implements EntityDao<Incident> {

    private static final String SELECT = """
            SELECT i.id, i.reference_code, i.title, i.description, i.category, i.severity, i.urgency,
                   i.affected_people, i.status, i.zone_id, z.name AS zone_name, i.road_id, r.name AS road_name,
                   i.location_note, i.reported_by, u.full_name AS reported_by_name, i.created_at, i.updated_at,
                   i.resolved_at,
                   (SELECT COUNT(*) FROM resource_assignments ra
                     WHERE ra.incident_id = i.id AND ra.released_at IS NULL) AS active_assignments
            FROM incidents i
            JOIN city_zones z ON z.id = i.zone_id
            LEFT JOIN roads r ON r.id = i.road_id
            LEFT JOIN users u ON u.id = i.reported_by
            """;

    private static final String ACTIVE_IN = "('REPORTED','ACKNOWLEDGED','DISPATCHED','IN_PROGRESS')";

    /** Whitelisted sort keys: user input selects a key, never a column name. */
    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "i.created_at",
            "severity", "FIELD(i.severity,'LOW','MEDIUM','HIGH','CRITICAL')",
            "urgency", "i.urgency",
            "status", "FIELD(i.status,'REPORTED','ACKNOWLEDGED','DISPATCHED','IN_PROGRESS','RESOLVED','CLOSED','CANCELLED')",
            "reference", "i.id",
            "title", "i.title",
            "zone", "z.name");

    public PageResult<Incident> search(Connection c, IncidentFilter f, PageRequest page) throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = where(f, params);
        long total = Jdbc.queryLong(c, "SELECT COUNT(*) FROM incidents i JOIN city_zones z ON z.id = i.zone_id"
                + where, params.toArray());
String sortKey = page.sort();
String orderBy = sortKey == null || sortKey.isBlank()
        ? "i.created_at"
        : SORTS.getOrDefault(sortKey, "i.created_at");
String order = orderBy + (page.ascending() ? " ASC" : " DESC");
               List<Object> pageParams = new ArrayList<>(params);
        pageParams.add(page.size());
        pageParams.add(page.offset());
        List<Incident> items = Jdbc.query(c, SELECT + where + " ORDER BY " + order + ", i.id DESC LIMIT ? OFFSET ?",
                IncidentDao::map, pageParams.toArray());
        return new PageResult<>(items, total, page.page(), page.size());
    }

    /** All matches up to {@code limit} rows (CSV export). */
    public List<Incident> searchAll(Connection c, IncidentFilter f, int limit) throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = where(f, params);
        params.add(limit);
        return Jdbc.query(c, SELECT + where + " ORDER BY i.created_at DESC, i.id DESC LIMIT ?",
                IncidentDao::map, params.toArray());
    }

    private static String where(IncidentFilter f, List<Object> params) {
        StringBuilder sql = new StringBuilder(" WHERE 1 = 1");
        if (f.q() != null) {
            sql.append(" AND (i.title LIKE ? OR i.reference_code LIKE ? OR i.description LIKE ? OR i.location_note LIKE ?)");
            String like = Jdbc.likePattern(f.q());
            for (int k = 0; k < 4; k++) {
                params.add(like);
            }
        }
        if (f.status() != null) {
            sql.append(" AND i.status = ?");
            params.add(f.status());
        }
        if ("active".equals(f.scope())) {
            sql.append(" AND i.status IN ").append(ACTIVE_IN);
        } else if ("closed".equals(f.scope())) {
            sql.append(" AND i.status NOT IN ").append(ACTIVE_IN);
        }
        if (f.severity() != null) {
            sql.append(" AND i.severity = ?");
            params.add(f.severity());
        }
        if (f.category() != null) {
            sql.append(" AND i.category = ?");
            params.add(f.category());
        }
        if (f.zoneId() != null) {
            sql.append(" AND i.zone_id = ?");
            params.add(f.zoneId());
        }
        if (f.days() != null) {
            sql.append(" AND i.created_at >= ?");
            params.add(Instant.now().minusSeconds(f.days() * 86_400L));
        }
        return sql.toString();
    }

    @Override
    public Optional<Incident> findById(Connection c, long id) throws SQLException {
        return Jdbc.queryOne(c, SELECT + " WHERE i.id = ?", IncidentDao::map, id);
    }

    /** Locks the incident row (used before changing related operational state). */
    public Optional<Incident> findByIdForUpdate(Connection c, long id) throws SQLException {
        // Lock only the incident row, then read the joined view.
        if (Jdbc.queryOne(c, "SELECT id FROM incidents WHERE id = ? FOR UPDATE", rs -> rs.getLong(1), id).isEmpty()) {
            return Optional.empty();
        }
        return findById(c, id);
    }

    public List<Incident> findActive(Connection c) throws SQLException {
        return Jdbc.query(c, SELECT + " WHERE i.status IN " + ACTIVE_IN + " ORDER BY i.created_at", IncidentDao::map);
    }

    /** Inserts the incident and assigns its human-readable reference (INC-00042). */
    @Override
    public long insert(Connection c, Incident i) throws SQLException {
        long id = Jdbc.insert(c, """
                INSERT INTO incidents (reference_code, title, description, category, severity, urgency,
                                       affected_people, status, zone_id, road_id, location_note, reported_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, "TMP-" + UUID.randomUUID(), i.getTitle(), i.getDescription(), i.getCategory(), i.getSeverity(),
                i.getUrgency(), i.getAffectedPeople(), i.getStatus(), i.getZoneId(), i.getRoadId(),
                i.getLocationNote(), i.getReportedById());
        Jdbc.update(c, "UPDATE incidents SET reference_code = ? WHERE id = ?", String.format("INC-%05d", id), id);
        return id;
    }

    public void updateDetails(Connection c, Incident i) throws SQLException {
        Jdbc.update(c, """
                UPDATE incidents SET title = ?, description = ?, category = ?, affected_people = ?, zone_id = ?,
                                     road_id = ?, location_note = ?
                WHERE id = ?
                """, i.getTitle(), i.getDescription(), i.getCategory(), i.getAffectedPeople(), i.getZoneId(),
                i.getRoadId(), i.getLocationNote(), i.getId());
    }

    public void updateStatus(Connection c, long id, IncidentStatus status, Instant resolvedAt) throws SQLException {
        Jdbc.update(c, "UPDATE incidents SET status = ?, resolved_at = ? WHERE id = ?", status, resolvedAt, id);
    }

    public void updatePriority(Connection c, long id, Severity severity, int urgency) throws SQLException {
        Jdbc.update(c, "UPDATE incidents SET severity = ?, urgency = ? WHERE id = ?", severity, urgency, id);
    }

    public void delete(Connection c, long id) throws SQLException {
        Jdbc.update(c, "DELETE FROM incidents WHERE id = ?", id);
    }

    // ----- aggregates -------------------------------------------------------------------

    public Map<Severity, Long> countActiveBySeverity(Connection c) throws SQLException {
        Map<Severity, Long> result = new EnumMap<>(Severity.class);
        for (Severity s : Severity.values()) {
            result.put(s, 0L);
        }
        Jdbc.query(c, "SELECT severity, COUNT(*) AS n FROM incidents WHERE status IN " + ACTIVE_IN
                + " GROUP BY severity", rs -> result.put(Severity.valueOf(rs.getString("severity")), rs.getLong("n")));
        return result;
    }

    public Map<Long, Long> countActiveByZone(Connection c) throws SQLException {
        Map<Long, Long> result = new HashMap<>();
        Jdbc.query(c, "SELECT zone_id, COUNT(*) AS n FROM incidents WHERE status IN " + ACTIVE_IN
                + " GROUP BY zone_id", rs -> result.put(rs.getLong("zone_id"), rs.getLong("n")));
        return result;
    }

    public Map<LocalDate, Long> dailyCreated(Connection c, Instant since) throws SQLException {
        return daily(c, "SELECT DATE(created_at) AS day, COUNT(*) AS n FROM incidents WHERE created_at >= ? "
                + "GROUP BY DATE(created_at)", since);
    }

    public Map<LocalDate, Long> dailyResolved(Connection c, Instant since) throws SQLException {
        return daily(c, "SELECT DATE(resolved_at) AS day, COUNT(*) AS n FROM incidents WHERE resolved_at >= ? "
                + "GROUP BY DATE(resolved_at)", since);
    }

    static Map<LocalDate, Long> daily(Connection c, String sql, Instant since) throws SQLException {
        Map<LocalDate, Long> result = new LinkedHashMap<>();
        Jdbc.query(c, sql, rs -> result.put(rs.getDate("day").toLocalDate(), rs.getLong("n")), since);
        return result;
    }

    // ----- history ------------------------------------------------------------------------

    public void addHistory(Connection c, long incidentId, Long actorId, String action, String from, String to,
                           String note) throws SQLException {
        Jdbc.update(c, """
                INSERT INTO incident_history (incident_id, actor_id, action, from_value, to_value, note)
                VALUES (?, ?, ?, ?, ?, ?)
                """, incidentId, actorId, action, from, to, note);
    }

    public List<IncidentHistoryEntry> history(Connection c, long incidentId) throws SQLException {
        return Jdbc.query(c, """
                SELECT h.id, h.incident_id, u.full_name AS actor_name, h.action, h.from_value, h.to_value,
                       h.note, h.created_at
                FROM incident_history h
                LEFT JOIN users u ON u.id = h.actor_id
                WHERE h.incident_id = ?
                ORDER BY h.created_at DESC, h.id DESC
                """, rs -> new IncidentHistoryEntry(rs.getLong("id"), rs.getLong("incident_id"),
                        rs.getString("actor_name") == null ? "System" : rs.getString("actor_name"),
                        rs.getString("action"), rs.getString("from_value"), rs.getString("to_value"),
                        rs.getString("note"), Jdbc.instant(rs, "created_at")), incidentId);
    }

    static Incident map(ResultSet rs) throws SQLException {
        Incident i = new Incident();
        i.setId(rs.getLong("id"));
        i.setReferenceCode(rs.getString("reference_code"));
        i.setTitle(rs.getString("title"));
        i.setDescription(rs.getString("description"));
        i.setCategory(Jdbc.enumValue(rs, "category", IncidentCategory.class));
        i.setSeverity(Jdbc.enumValue(rs, "severity", Severity.class));
        i.setUrgency(rs.getInt("urgency"));
        i.setAffectedPeople(rs.getInt("affected_people"));
        i.setStatus(Jdbc.enumValue(rs, "status", IncidentStatus.class));
        i.setZoneId(rs.getLong("zone_id"));
        i.setZoneName(rs.getString("zone_name"));
        i.setRoadId(Jdbc.nullableLong(rs, "road_id"));
        i.setRoadName(rs.getString("road_name"));
        i.setLocationNote(rs.getString("location_note"));
        i.setReportedById(Jdbc.nullableLong(rs, "reported_by"));
        i.setReportedByName(rs.getString("reported_by_name"));
        i.setCreatedAt(Jdbc.instant(rs, "created_at"));
        i.setUpdatedAt(Jdbc.instant(rs, "updated_at"));
        i.setResolvedAt(Jdbc.instant(rs, "resolved_at"));
        i.setActiveAssignments(rs.getInt("active_assignments"));
        return i;
    }
}
