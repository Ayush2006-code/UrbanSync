package com.urbansync.dao;

import com.urbansync.dto.Filters.ComplaintFilter;
import com.urbansync.dto.PageRequest;
import com.urbansync.dto.PageResult;
import com.urbansync.model.Complaint;
import com.urbansync.model.ComplaintEnums;
import com.urbansync.model.Records.ComplaintHistoryEntry;
import com.urbansync.model.Role;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Persistence for {@code complaints} and {@code complaint_history}. */
public class ComplaintDao implements EntityDao<Complaint> {

    private static final String SELECT = """
            SELECT c.id, c.reference_code, c.resident_id, u.full_name AS resident_name, c.category, c.title,
                   c.description, c.zone_id, z.name AS zone_name, c.location_note, c.priority, c.status,
                   c.resolution_note, c.linked_incident_id, i.reference_code AS linked_incident_ref,
                   c.created_at, c.updated_at, c.resolved_at
            FROM complaints c
            JOIN users u ON u.id = c.resident_id
            JOIN city_zones z ON z.id = c.zone_id
            LEFT JOIN incidents i ON i.id = c.linked_incident_id
            """;

    private static final String OPEN_IN = "('SUBMITTED','UNDER_REVIEW','IN_PROGRESS')";

    private static final Map<String, String> SORTS = Map.of(
            "createdAt", "c.created_at",
            "priority", "FIELD(c.priority,'LOW','MEDIUM','HIGH')",
            "status", "FIELD(c.status,'SUBMITTED','UNDER_REVIEW','IN_PROGRESS','RESOLVED','REJECTED')",
            "category", "c.category",
            "reference", "c.id",
            "zone", "z.name");

    public PageResult<Complaint> search(Connection c, ComplaintFilter f, PageRequest page) throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = where(f, params);
        long total = Jdbc.queryLong(c, "SELECT COUNT(*) FROM complaints c JOIN city_zones z ON z.id = c.zone_id"
                + where, params.toArray());
        String sortKey = page.sort();
String orderBy = sortKey == null || sortKey.isBlank()
        ? "c.created_at"
        : SORTS.getOrDefault(sortKey, "c.created_at");
String order = orderBy + (page.ascending() ? " ASC" : " DESC");
        List<Object> pageParams = new ArrayList<>(params);
        pageParams.add(page.size());
        pageParams.add(page.offset());
        List<Complaint> items = Jdbc.query(c, SELECT + where + " ORDER BY " + order + ", c.id DESC LIMIT ? OFFSET ?",
                ComplaintDao::map, pageParams.toArray());
        return new PageResult<>(items, total, page.page(), page.size());
    }

    public List<Complaint> searchAll(Connection c, ComplaintFilter f, int limit) throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = where(f, params);
        params.add(limit);
        return Jdbc.query(c, SELECT + where + " ORDER BY c.created_at DESC, c.id DESC LIMIT ?",
                ComplaintDao::map, params.toArray());
    }

    private static String where(ComplaintFilter f, List<Object> params) {
        StringBuilder sql = new StringBuilder(" WHERE 1 = 1");
        if (f.residentId() != null) {
            sql.append(" AND c.resident_id = ?");
            params.add(f.residentId());
        }
        if (f.q() != null) {
            sql.append(" AND (c.title LIKE ? OR c.reference_code LIKE ? OR c.description LIKE ?)");
            String like = Jdbc.likePattern(f.q());
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (f.status() != null) {
            sql.append(" AND c.status = ?");
            params.add(f.status());
        }
        if (Boolean.TRUE.equals(f.openOnly())) {
            sql.append(" AND c.status IN ").append(OPEN_IN);
        }
        if (f.category() != null) {
            sql.append(" AND c.category = ?");
            params.add(f.category());
        }
        if (f.priority() != null) {
            sql.append(" AND c.priority = ?");
            params.add(f.priority());
        }
        if (f.zoneId() != null) {
            sql.append(" AND c.zone_id = ?");
            params.add(f.zoneId());
        }
        if (f.days() != null) {
            sql.append(" AND c.created_at >= ?");
            params.add(Instant.now().minusSeconds(f.days() * 86_400L));
        }
        return sql.toString();
    }

    @Override
    public Optional<Complaint> findById(Connection c, long id) throws SQLException {
        return Jdbc.queryOne(c, SELECT + " WHERE c.id = ?", ComplaintDao::map, id);
    }

    public Optional<Complaint> findByIdForUpdate(Connection c, long id) throws SQLException {
        if (Jdbc.queryOne(c, "SELECT id FROM complaints WHERE id = ? FOR UPDATE", rs -> rs.getLong(1), id).isEmpty()) {
            return Optional.empty();
        }
        return findById(c, id);
    }

    @Override
    public long insert(Connection c, Complaint x) throws SQLException {
        long id = Jdbc.insert(c, """
                INSERT INTO complaints (reference_code, resident_id, category, title, description, zone_id,
                                        location_note, priority, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, "TMP-" + UUID.randomUUID(), x.getResidentId(), x.getCategory(), x.getTitle(), x.getDescription(),
                x.getZoneId(), x.getLocationNote(), x.getPriority(), x.getStatus());
        Jdbc.update(c, "UPDATE complaints SET reference_code = ? WHERE id = ?", String.format("CMP-%05d", id), id);
        return id;
    }

    public void updateStatus(Connection c, long id, ComplaintEnums.Status status, String resolutionNote,
                             Instant resolvedAt) throws SQLException {
        Jdbc.update(c, "UPDATE complaints SET status = ?, resolution_note = ?, resolved_at = ? WHERE id = ?",
                status, resolutionNote, resolvedAt, id);
    }

    public void updatePriority(Connection c, long id, ComplaintEnums.Priority priority) throws SQLException {
        Jdbc.update(c, "UPDATE complaints SET priority = ? WHERE id = ?", priority, id);
    }

    public void linkIncident(Connection c, long id, long incidentId) throws SQLException {
        Jdbc.update(c, "UPDATE complaints SET linked_incident_id = ? WHERE id = ?", incidentId, id);
    }

    // ----- aggregates -------------------------------------------------------------------

    public long countOpen(Connection c) throws SQLException {
        return Jdbc.queryLong(c, "SELECT COUNT(*) FROM complaints WHERE status IN " + OPEN_IN);
    }

    public long countOpenOlderThan(Connection c, Instant before) throws SQLException {
        return Jdbc.queryLong(c, "SELECT COUNT(*) FROM complaints WHERE status IN " + OPEN_IN + " AND created_at < ?",
                before);
    }

    public Map<Long, Long> countOpenByZone(Connection c) throws SQLException {
        Map<Long, Long> result = new java.util.HashMap<>();
        Jdbc.query(c, "SELECT zone_id, COUNT(*) AS n FROM complaints WHERE status IN " + OPEN_IN + " GROUP BY zone_id",
                rs -> result.put(rs.getLong("zone_id"), rs.getLong("n")));
        return result;
    }

    public Map<ComplaintEnums.Status, Long> countByStatus(Connection c, Long residentId) throws SQLException {
        Map<ComplaintEnums.Status, Long> result = new EnumMap<>(ComplaintEnums.Status.class);
        for (ComplaintEnums.Status s : ComplaintEnums.Status.values()) {
            result.put(s, 0L);
        }
        String sql = "SELECT status, COUNT(*) AS n FROM complaints"
                + (residentId == null ? "" : " WHERE resident_id = ?") + " GROUP BY status";
        Object[] params = residentId == null ? new Object[0] : new Object[]{residentId};
        Jdbc.query(c, sql, rs -> result.put(ComplaintEnums.Status.valueOf(rs.getString("status")), rs.getLong("n")),
                params);
        return result;
    }

    public Map<ComplaintEnums.Category, Long> countOpenByCategory(Connection c) throws SQLException {
        Map<ComplaintEnums.Category, Long> result = new EnumMap<>(ComplaintEnums.Category.class);
        Jdbc.query(c, "SELECT category, COUNT(*) AS n FROM complaints WHERE status IN " + OPEN_IN
                        + " GROUP BY category",
                rs -> result.put(ComplaintEnums.Category.valueOf(rs.getString("category")), rs.getLong("n")));
        return result;
    }

    public Map<LocalDate, Long> dailyCreated(Connection c, Instant since) throws SQLException {
        return IncidentDao.daily(c, "SELECT DATE(created_at) AS day, COUNT(*) AS n FROM complaints "
                + "WHERE created_at >= ? GROUP BY DATE(created_at)", since);
    }

    // ----- history ------------------------------------------------------------------------

    public void addHistory(Connection c, long complaintId, Long actorId, Role actorRole, ComplaintEnums.Status from,
                           ComplaintEnums.Status to, String note) throws SQLException {
        Jdbc.update(c, """
                INSERT INTO complaint_history (complaint_id, actor_id, actor_role, from_status, to_status, note)
                VALUES (?, ?, ?, ?, ?, ?)
                """, complaintId, actorId, actorRole, from, to, note);
    }

    public List<ComplaintHistoryEntry> history(Connection c, long complaintId) throws SQLException {
        return Jdbc.query(c, """
                SELECT h.id, h.complaint_id, u.full_name AS actor_name, h.actor_role, h.from_status, h.to_status,
                       h.note, h.created_at
                FROM complaint_history h
                LEFT JOIN users u ON u.id = h.actor_id
                WHERE h.complaint_id = ?
                ORDER BY h.created_at DESC, h.id DESC
                """, rs -> new ComplaintHistoryEntry(rs.getLong("id"), rs.getLong("complaint_id"),
                        rs.getString("actor_name") == null ? "System" : rs.getString("actor_name"),
                        Jdbc.enumValue(rs, "actor_role", Role.class), rs.getString("from_status"),
                        rs.getString("to_status"), rs.getString("note"), Jdbc.instant(rs, "created_at")),
                complaintId);
    }

    static Complaint map(ResultSet rs) throws SQLException {
        Complaint x = new Complaint();
        x.setId(rs.getLong("id"));
        x.setReferenceCode(rs.getString("reference_code"));
        x.setResidentId(rs.getLong("resident_id"));
        x.setResidentName(rs.getString("resident_name"));
        x.setCategory(Jdbc.enumValue(rs, "category", ComplaintEnums.Category.class));
        x.setTitle(rs.getString("title"));
        x.setDescription(rs.getString("description"));
        x.setZoneId(rs.getLong("zone_id"));
        x.setZoneName(rs.getString("zone_name"));
        x.setLocationNote(rs.getString("location_note"));
        x.setPriority(Jdbc.enumValue(rs, "priority", ComplaintEnums.Priority.class));
        x.setStatus(Jdbc.enumValue(rs, "status", ComplaintEnums.Status.class));
        x.setResolutionNote(rs.getString("resolution_note"));
        x.setLinkedIncidentId(Jdbc.nullableLong(rs, "linked_incident_id"));
        x.setLinkedIncidentRef(rs.getString("linked_incident_ref"));
        x.setCreatedAt(Jdbc.instant(rs, "created_at"));
        x.setUpdatedAt(Jdbc.instant(rs, "updated_at"));
        x.setResolvedAt(Jdbc.instant(rs, "resolved_at"));
        return x;
    }
}
