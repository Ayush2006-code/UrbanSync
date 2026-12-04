package com.urbansync.dao;

import com.urbansync.dto.Filters.ResourceFilter;
import com.urbansync.model.Records.Assignment;
import com.urbansync.model.Resource;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ResourceType;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Persistence for {@code resources} and {@code resource_assignments}. */
public class ResourceDao implements EntityDao<Resource> {

    private static final String SELECT = """
            SELECT r.id, r.code, r.name, r.resource_type, r.status, r.home_zone_id, z.name AS home_zone_name,
                   r.crew_size, r.last_maintenance_at, r.notes, r.created_at, r.updated_at,
                   ra.incident_id AS current_incident_id, i.reference_code AS current_incident_ref,
                   i.zone_id AS current_incident_zone_id
            FROM resources r
            JOIN city_zones z ON z.id = r.home_zone_id
            LEFT JOIN resource_assignments ra ON ra.resource_id = r.id AND ra.released_at IS NULL
            LEFT JOIN incidents i ON i.id = ra.incident_id
            """;

    private static final String SELECT_ASSIGNMENT = """
            SELECT ra.id, ra.resource_id, r.code AS resource_code, r.name AS resource_name, r.resource_type,
                   ra.incident_id, i.reference_code AS incident_ref, i.title AS incident_title, ra.assigned_at,
                   ab.full_name AS assigned_by_name, ra.released_at, rb.full_name AS released_by_name, ra.release_note
            FROM resource_assignments ra
            JOIN resources r ON r.id = ra.resource_id
            JOIN incidents i ON i.id = ra.incident_id
            LEFT JOIN users ab ON ab.id = ra.assigned_by
            LEFT JOIN users rb ON rb.id = ra.released_by
            """;

    public List<Resource> search(Connection c, ResourceFilter f) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (f.q() != null) {
            sql.append(" AND (r.name LIKE ? OR r.code LIKE ?)");
            String like = Jdbc.likePattern(f.q());
            params.add(like);
            params.add(like);
        }
        if (f.type() != null) {
            sql.append(" AND r.resource_type = ?");
            params.add(f.type());
        }
        if (f.status() != null) {
            sql.append(" AND r.status = ?");
            params.add(f.status());
        }
        if (f.zoneId() != null) {
            sql.append(" AND r.home_zone_id = ?");
            params.add(f.zoneId());
        }
        sql.append(" ORDER BY r.resource_type, r.code");
        return Jdbc.query(c, sql.toString(), ResourceDao::map, params.toArray());
    }

    public List<Resource> findAll(Connection c) throws SQLException {
        return Jdbc.query(c, SELECT + " ORDER BY r.resource_type, r.code", ResourceDao::map);
    }

    @Override
    public Optional<Resource> findById(Connection c, long id) throws SQLException {
        return Jdbc.queryOne(c, SELECT + " WHERE r.id = ?", ResourceDao::map, id);
    }

    /** Locks the resource row so two dispatchers cannot assign it at the same time. */
    public Optional<Resource> findByIdForUpdate(Connection c, long id) throws SQLException {
        if (Jdbc.queryOne(c, "SELECT id FROM resources WHERE id = ? FOR UPDATE", rs -> rs.getLong(1), id).isEmpty()) {
            return Optional.empty();
        }
        return findById(c, id);
    }

    public boolean codeExists(Connection c, String code, long excludeId) throws SQLException {
        return Jdbc.queryLong(c, "SELECT COUNT(*) FROM resources WHERE code = ? AND id <> ?", code, excludeId) > 0;
    }

    @Override
    public long insert(Connection c, Resource r) throws SQLException {
        return Jdbc.insert(c, """
                INSERT INTO resources (code, name, resource_type, status, home_zone_id, crew_size, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, r.getCode(), r.getName(), r.getResourceType(), r.getStatus(), r.getHomeZoneId(),
                r.getCrewSize(), r.getNotes());
    }

    public void updateDetails(Connection c, Resource r) throws SQLException {
        Jdbc.update(c, """
                UPDATE resources SET code = ?, name = ?, resource_type = ?, home_zone_id = ?, crew_size = ?, notes = ?
                WHERE id = ?
                """, r.getCode(), r.getName(), r.getResourceType(), r.getHomeZoneId(), r.getCrewSize(),
                r.getNotes(), r.getId());
    }

    public void updateStatus(Connection c, long id, ResourceStatus status) throws SQLException {
        Jdbc.update(c, "UPDATE resources SET status = ? WHERE id = ?", status, id);
    }

    public void markMaintained(Connection c, long id, Instant when) throws SQLException {
        Jdbc.update(c, "UPDATE resources SET last_maintenance_at = ? WHERE id = ?", when, id);
    }

    // ----- assignments --------------------------------------------------------------------

    public long insertAssignment(Connection c, long resourceId, long incidentId, Long assignedBy) throws SQLException {
        return Jdbc.insert(c, "INSERT INTO resource_assignments (resource_id, incident_id, assigned_by) VALUES (?, ?, ?)",
                resourceId, incidentId, assignedBy);
    }

    public Optional<Assignment> findOpenAssignment(Connection c, long resourceId) throws SQLException {
        return Jdbc.queryOne(c, SELECT_ASSIGNMENT + " WHERE ra.resource_id = ? AND ra.released_at IS NULL",
                ResourceDao::mapAssignment, resourceId);
    }

    public List<Assignment> openAssignmentsForIncident(Connection c, long incidentId) throws SQLException {
        return Jdbc.query(c, SELECT_ASSIGNMENT + " WHERE ra.incident_id = ? AND ra.released_at IS NULL ORDER BY ra.id",
                ResourceDao::mapAssignment, incidentId);
    }

    public void releaseAssignment(Connection c, long assignmentId, Long releasedBy, String note, Instant when)
            throws SQLException {
        Jdbc.update(c, """
                UPDATE resource_assignments SET released_at = ?, released_by = ?, release_note = ?
                WHERE id = ? AND released_at IS NULL
                """, when, releasedBy, note, assignmentId);
    }

    public List<Assignment> assignmentsForIncident(Connection c, long incidentId) throws SQLException {
        return Jdbc.query(c, SELECT_ASSIGNMENT + " WHERE ra.incident_id = ? ORDER BY ra.assigned_at DESC, ra.id DESC",
                ResourceDao::mapAssignment, incidentId);
    }

    public List<Assignment> assignmentsForResource(Connection c, long resourceId, int limit) throws SQLException {
        return Jdbc.query(c, SELECT_ASSIGNMENT
                        + " WHERE ra.resource_id = ? ORDER BY ra.assigned_at DESC, ra.id DESC LIMIT ?",
                ResourceDao::mapAssignment, resourceId, limit);
    }

    public long countAssignmentsSince(Connection c, Instant since) throws SQLException {
        return Jdbc.queryLong(c, "SELECT COUNT(*) FROM resource_assignments WHERE assigned_at >= ?", since);
    }

    static Resource map(ResultSet rs) throws SQLException {
        Resource r = new Resource();
        r.setId(rs.getLong("id"));
        r.setCode(rs.getString("code"));
        r.setName(rs.getString("name"));
        r.setResourceType(Jdbc.enumValue(rs, "resource_type", ResourceType.class));
        r.setStatus(Jdbc.enumValue(rs, "status", ResourceStatus.class));
        r.setHomeZoneId(rs.getLong("home_zone_id"));
        r.setHomeZoneName(rs.getString("home_zone_name"));
        r.setCrewSize(rs.getInt("crew_size"));
        r.setLastMaintenanceAt(Jdbc.instant(rs, "last_maintenance_at"));
        r.setNotes(rs.getString("notes"));
        r.setCreatedAt(Jdbc.instant(rs, "created_at"));
        r.setUpdatedAt(Jdbc.instant(rs, "updated_at"));
        r.setCurrentIncidentId(Jdbc.nullableLong(rs, "current_incident_id"));
        r.setCurrentIncidentRef(rs.getString("current_incident_ref"));
        r.setCurrentIncidentZoneId(Jdbc.nullableLong(rs, "current_incident_zone_id"));
        return r;
    }

    static Assignment mapAssignment(ResultSet rs) throws SQLException {
        return new Assignment(rs.getLong("id"), rs.getLong("resource_id"), rs.getString("resource_code"),
                rs.getString("resource_name"), Jdbc.enumValue(rs, "resource_type", ResourceType.class),
                rs.getLong("incident_id"), rs.getString("incident_ref"), rs.getString("incident_title"),
                Jdbc.instant(rs, "assigned_at"), rs.getString("assigned_by_name"), Jdbc.instant(rs, "released_at"),
                rs.getString("released_by_name"), rs.getString("release_note"));
    }
}
