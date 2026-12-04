package com.urbansync.service;

import com.urbansync.dao.AlertDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.ZoneDao;
import com.urbansync.exception.NotFoundException;
import com.urbansync.model.Alert;
import com.urbansync.model.AlertEnums;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Input;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * City alerts. Residents only ever see PUBLIC alerts; staff see PUBLIC and STAFF alerts.
 * Other services raise automatic alerts through {@link #raise} inside their own transaction.
 */
public class AlertService {

    private final AlertDao dao;
    private final ZoneDao zones;
    private final ActivityService activity;
    private final TransactionManager tx;

    public AlertService(AlertDao dao, ZoneDao zones, ActivityService activity, TransactionManager tx) {
        this.dao = dao;
        this.zones = zones;
        this.activity = activity;
        this.tx = tx;
    }

    /** Audiences the user may read. */
    public static Set<AlertEnums.Audience> audiencesFor(SessionUser user) {
        return user.can(Permission.ALERT_VIEW_STAFF)
                ? EnumSet.of(AlertEnums.Audience.PUBLIC, AlertEnums.Audience.STAFF)
                : EnumSet.of(AlertEnums.Audience.PUBLIC);
    }

    public List<Alert> list(SessionUser user, boolean includeInactive, AlertEnums.Severity severity, int limit) {
        AccessPolicy.require(user, Permission.ALERT_VIEW_PUBLIC);
        // Only managers can browse inactive/expired alerts.
        boolean history = includeInactive && user.can(Permission.ALERT_MANAGE);
        return tx.read(c -> dao.list(c, user.id(), audiencesFor(user), history, severity, limit));
    }

    public List<Alert> list(Connection c, SessionUser user, int limit) throws SQLException {
        return dao.list(c, user.id(), audiencesFor(user), false, null, limit);
    }

    public long unreadCount(SessionUser user) {
        AccessPolicy.require(user, Permission.ALERT_VIEW_PUBLIC);
        return tx.read(c -> dao.countUnread(c, user.id(), audiencesFor(user)));
    }

    public void markRead(SessionUser user, long alertId) {
        AccessPolicy.require(user, Permission.ALERT_VIEW_PUBLIC);
        tx.inTransaction(c -> {
            Alert alert = dao.findById(c, user.id(), alertId)
                    .filter(a -> audiencesFor(user).contains(a.getAudience()))
                    .orElseThrow(() -> new NotFoundException("Alert not found."));
            dao.markRead(c, alert.getId(), user.id());
            return null;
        });
    }

    public int markAllRead(SessionUser user) {
        AccessPolicy.require(user, Permission.ALERT_VIEW_PUBLIC);
        return tx.inTransaction(c -> dao.markAllRead(c, user.id(), audiencesFor(user)));
    }

    /** Manual alert created by an administrator. */
    public Alert create(SessionUser user, Input in) {
        AccessPolicy.require(user, Permission.ALERT_MANAGE);
        Alert a = new Alert();
        a.setTitle(in.text("title", "Title", true, 160));
        a.setMessage(in.text("message", "Message", true, 600));
        a.setSeverity(in.enumValue("severity", "Severity", AlertEnums.Severity.class, true));
        a.setAudience(in.enumValue("audience", "Audience", AlertEnums.Audience.class, true));
        a.setZoneId(in.id("zoneId", "Zone", false));
        Integer hours = in.integer("expiresInHours", "Expires in", false, 1, 24 * 30);
        in.validate();
        a.setSourceType(AlertEnums.Source.MANUAL);
        if (hours != null) {
            a.setExpiresAt(Instant.now().plus(hours, ChronoUnit.HOURS));
        }
        return tx.inTransaction(c -> {
            if (a.getZoneId() != null && !zones.exists(c, a.getZoneId())) {
                throw new NotFoundException("Zone not found.");
            }
            long id = dao.insert(c, a, user.id());
            activity.record(c, user, "ALERT_CREATED", ActivityService.ALERT, id,
                    a.getAudience() + " " + a.getSeverity() + ": " + a.getTitle());
            return dao.findById(c, user.id(), id).orElseThrow();
        });
    }

    public void deactivate(SessionUser user, long alertId) {
        AccessPolicy.require(user, Permission.ALERT_MANAGE);
        tx.inTransaction(c -> {
            Alert a = dao.findById(c, user.id(), alertId).orElseThrow(() -> new NotFoundException("Alert not found."));
            dao.deactivate(c, alertId);
            activity.record(c, user, "ALERT_DEACTIVATED", ActivityService.ALERT, alertId, a.getTitle());
            return null;
        });
    }

    /** Raises an automatic alert inside the caller's transaction. */
    public long raise(Connection c, String title, String message, AlertEnums.Severity severity,
                      AlertEnums.Audience audience, Long zoneId, AlertEnums.Source source, Long sourceId)
            throws SQLException {
        Alert a = new Alert();
        a.setTitle(title);
        a.setMessage(message);
        a.setSeverity(severity);
        a.setAudience(audience);
        a.setZoneId(zoneId);
        a.setSourceType(source);
        a.setSourceId(sourceId);
        return dao.insert(c, a, null);
    }
}
