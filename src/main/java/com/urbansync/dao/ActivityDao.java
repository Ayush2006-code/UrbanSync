package com.urbansync.dao;

import com.urbansync.dto.Filters.ActivityFilter;
import com.urbansync.dto.PageRequest;
import com.urbansync.dto.PageResult;
import com.urbansync.model.Records.ActivityEntry;
import com.urbansync.model.Role;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Persistence for the {@code activity_logs} audit trail. */
public class ActivityDao {

    private static final String SELECT = """
            SELECT l.id, l.actor_id, u.full_name AS actor_name, l.actor_role, l.action, l.entity_type, l.entity_id,
                   l.details, l.created_at
            FROM activity_logs l
            LEFT JOIN users u ON u.id = l.actor_id
            """;

    public void insert(Connection c, Long actorId, Role actorRole, String action, String entityType, Long entityId,
                       String details, String ipAddress) throws SQLException {
        Jdbc.update(c, """
                INSERT INTO activity_logs (actor_id, actor_role, action, entity_type, entity_id, details, ip_address)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, actorId, actorRole, action, entityType, entityId, details, ipAddress);
    }

    /**
     * @param allowedEntityTypes when non-null, only these entity types are returned
     *                           (planners see operational activity only)
     */
    public PageResult<ActivityEntry> search(Connection c, ActivityFilter f, Set<String> allowedEntityTypes,
                                            PageRequest page) throws SQLException {
        List<Object> params = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (allowedEntityTypes != null) {
            where.append(" AND l.entity_type IN (")
                    .append(String.join(",", Collections.nCopies(allowedEntityTypes.size(), "?"))).append(")");
            params.addAll(allowedEntityTypes);
        }
        if (f.entityType() != null) {
            where.append(" AND l.entity_type = ?");
            params.add(f.entityType());
        }
        if (f.q() != null) {
            where.append(" AND (l.action LIKE ? OR l.details LIKE ? OR u.full_name LIKE ?)");
            String like = Jdbc.likePattern(f.q());
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (f.days() != null) {
            where.append(" AND l.created_at >= ?");
            params.add(Instant.now().minusSeconds(f.days() * 86_400L));
        }
        long total = Jdbc.queryLong(c, "SELECT COUNT(*) FROM activity_logs l LEFT JOIN users u ON u.id = l.actor_id"
                + where, params.toArray());
        List<Object> pageParams = new ArrayList<>(params);
        pageParams.add(page.size());
        pageParams.add(page.offset());
        List<ActivityEntry> items = Jdbc.query(c, SELECT + where + " ORDER BY l.created_at DESC, l.id DESC LIMIT ? OFFSET ?",
                ActivityDao::map, pageParams.toArray());
        return new PageResult<>(items, total, page.page(), page.size());
    }

    static ActivityEntry map(ResultSet rs) throws SQLException {
        return new ActivityEntry(rs.getLong("id"), Jdbc.nullableLong(rs, "actor_id"),
                rs.getString("actor_name") == null ? "System" : rs.getString("actor_name"),
                Jdbc.enumValue(rs, "actor_role", Role.class), rs.getString("action"), rs.getString("entity_type"),
                Jdbc.nullableLong(rs, "entity_id"), rs.getString("details"), Jdbc.instant(rs, "created_at"));
    }
}
