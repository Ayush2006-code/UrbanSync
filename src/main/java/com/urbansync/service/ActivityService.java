package com.urbansync.service;

import com.urbansync.dao.ActivityDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dto.Filters.ActivityFilter;
import com.urbansync.dto.PageRequest;
import com.urbansync.dto.PageResult;
import com.urbansync.model.Records.ActivityEntry;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.RequestContext;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Strings;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Set;

/**
 * Writes and reads the audit trail. Writes happen inside the caller's transaction so an
 * operation and its audit entry are committed (or rolled back) together.
 */
public class ActivityService {

    /** Entity types written to the log. */
    public static final String INCIDENT = "INCIDENT";
    public static final String RESOURCE = "RESOURCE";
    public static final String ROAD = "ROAD";
    public static final String COMPLAINT = "COMPLAINT";
    public static final String SIMULATION = "SIMULATION";
    public static final String ALERT = "ALERT";
    public static final String USER = "USER";
    public static final String AUTH = "AUTH";
    public static final String SETTING = "SETTING";

    /** What planners may see: operational events only (no logins, user or settings changes). */
    public static final Set<String> OPERATIONAL_TYPES = Set.of(INCIDENT, RESOURCE, ROAD, COMPLAINT, SIMULATION, ALERT);

    private final ActivityDao dao;
    private final TransactionManager tx;

    public ActivityService(ActivityDao dao, TransactionManager tx) {
        this.dao = dao;
        this.tx = tx;
    }

    /** Records an activity on the given connection (same transaction as the change). */
    public void record(Connection c, SessionUser actor, String action, String entityType, Long entityId,
                       String details) throws SQLException {
        dao.insert(c, actor == null ? null : actor.id(), actor == null ? null : actor.role(), action, entityType,
                entityId, Strings.truncate(details, 500), RequestContext.clientIp());
    }

    /** Records an activity in its own short transaction (used where no other change is made). */
    public void recordStandalone(SessionUser actor, String action, String entityType, Long entityId, String details) {
        tx.inTransaction(c -> {
            record(c, actor, action, entityType, entityId, details);
            return null;
        });
    }

    public PageResult<ActivityEntry> search(SessionUser user, ActivityFilter filter, PageRequest page) {
        AccessPolicy.require(user, Permission.ACTIVITY_VIEW_OPERATIONAL);
        Set<String> allowed = user.can(Permission.ACTIVITY_VIEW_ALL) ? null : OPERATIONAL_TYPES;
        return tx.read(c -> dao.search(c, filter, allowed, page));
    }

    /** Most recent visible activity for dashboards (uses the caller's connection). */
    public PageResult<ActivityEntry> recent(Connection c, SessionUser user, int limit) throws SQLException {
        Set<String> allowed = user.can(Permission.ACTIVITY_VIEW_ALL) ? null : OPERATIONAL_TYPES;
        return dao.search(c, new ActivityFilter(null, null, null), allowed, PageRequest.of(1, limit));
    }
}
