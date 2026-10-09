package com.urbansync.dao;

import com.urbansync.model.Alert;
import com.urbansync.model.AlertEnums;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Persistence for {@code alerts} and per-user read state ({@code alert_reads}). */
public class AlertDao {

    private static final String SELECT = """
            SELECT a.id, a.title, a.message, a.severity, a.audience, a.zone_id, z.name AS zone_name, a.source_type,
                   a.source_id, a.active, a.created_at, a.expires_at,
                   CASE WHEN ar.user_id IS NULL THEN FALSE ELSE TRUE END AS is_read
            FROM alerts a
            LEFT JOIN city_zones z ON z.id = a.zone_id
            LEFT JOIN alert_reads ar ON ar.alert_id = a.id AND ar.user_id = ?
            """;

    private static final String CURRENT = " a.active = TRUE AND (a.expires_at IS NULL OR a.expires_at > ?)";

    /**
     * Alerts visible to the given audiences, newest first, with the viewer's read flag.
     * {@code includeInactive} lists deactivated/expired alerts too (staff history view).
     */
    public List<Alert> list(Connection c, long viewerId, Set<AlertEnums.Audience> audiences, boolean includeInactive,
                            AlertEnums.Severity severity, int limit) throws SQLException {
        List<Object> params = new ArrayList<>();
        params.add(viewerId);
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE a.audience IN (")
                .append(placeholders(audiences.size())).append(")");
        params.addAll(audiences);
        if (!includeInactive) {
            sql.append(" AND").append(CURRENT);
            params.add(Instant.now());
        }
        if (severity != null) {
            sql.append(" AND a.severity = ?");
            params.add(severity);
        }
        sql.append(" ORDER BY a.created_at DESC, a.id DESC LIMIT ?");
        params.add(limit);
        return Jdbc.query(c, sql.toString(), AlertDao::map, params.toArray());
    }

    public Optional<Alert> findById(Connection c, long viewerId, long id) throws SQLException {
        return Jdbc.queryOne(c, SELECT + " WHERE a.id = ?", AlertDao::map, viewerId, id);
    }

    public long countUnread(Connection c, long viewerId, Set<AlertEnums.Audience> audiences) throws SQLException {
        List<Object> params = new ArrayList<>(audiences);
        params.add(Instant.now());
        params.add(viewerId);
        return Jdbc.queryLong(c, "SELECT COUNT(*) FROM alerts a WHERE a.audience IN (" + placeholders(audiences.size())
                + ") AND" + CURRENT
                + " AND NOT EXISTS (SELECT 1 FROM alert_reads ar WHERE ar.alert_id = a.id AND ar.user_id = ?)",
                params.toArray());
    }

    public void markRead(Connection c, long alertId, long userId) throws SQLException {
        Jdbc.update(c, "INSERT IGNORE INTO alert_reads (alert_id, user_id) VALUES (?, ?)", alertId, userId);
    }

    public int markAllRead(Connection c, long userId, Set<AlertEnums.Audience> audiences) throws SQLException {
        List<Object> params = new ArrayList<>();
        params.add(userId);
        params.addAll(audiences);
        params.add(Instant.now());
        return Jdbc.update(c, "INSERT IGNORE INTO alert_reads (alert_id, user_id) SELECT a.id, ? FROM alerts a "
                + "WHERE a.audience IN (" + placeholders(audiences.size()) + ") AND" + CURRENT, params.toArray());
    }

    public long insert(Connection c, Alert a, Long createdBy) throws SQLException {
        return Jdbc.insert(c, """
                INSERT INTO alerts (title, message, severity, audience, zone_id, source_type, source_id, active,
                                    created_by, expires_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, TRUE, ?, ?)
                """, a.getTitle(), a.getMessage(), a.getSeverity(), a.getAudience(), a.getZoneId(), a.getSourceType(),
                a.getSourceId(), createdBy, a.getExpiresAt());
    }

    public void deactivate(Connection c, long id) throws SQLException {
        Jdbc.update(c, "UPDATE alerts SET active = FALSE WHERE id = ?", id);
    }

    /** Deactivates the automatic alerts raised for one source record (e.g. a reopened road). */
    public int deactivateBySource(Connection c, AlertEnums.Source source, long sourceId) throws SQLException {
        return Jdbc.update(c, "UPDATE alerts SET active = FALSE WHERE source_type = ? AND source_id = ? AND active = TRUE",
                source, sourceId);
    }

    public boolean existsActiveForSource(Connection c, AlertEnums.Source source, long sourceId,
                                         AlertEnums.Audience audience) throws SQLException {
        return Jdbc.queryLong(c, "SELECT COUNT(*) FROM alerts WHERE source_type = ? AND source_id = ? "
                + "AND audience = ? AND active = TRUE", source, sourceId, audience) > 0;
    }

    private static String placeholders(int n) {
        return String.join(",", Collections.nCopies(Math.max(1, n), "?"));
    }

    static Alert map(ResultSet rs) throws SQLException {
        Alert a = new Alert();
        a.setId(rs.getLong("id"));
        a.setTitle(rs.getString("title"));
        a.setMessage(rs.getString("message"));
        a.setSeverity(Jdbc.enumValue(rs, "severity", AlertEnums.Severity.class));
        a.setAudience(Jdbc.enumValue(rs, "audience", AlertEnums.Audience.class));
        a.setZoneId(Jdbc.nullableLong(rs, "zone_id"));
        a.setZoneName(rs.getString("zone_name"));
        a.setSourceType(Jdbc.enumValue(rs, "source_type", AlertEnums.Source.class));
        a.setSourceId(Jdbc.nullableLong(rs, "source_id"));
        a.setActive(rs.getBoolean("active"));
        a.setCreatedAt(Jdbc.instant(rs, "created_at"));
        a.setExpiresAt(Jdbc.instant(rs, "expires_at"));
        a.setRead(rs.getBoolean("is_read"));
        return a;
    }
}
