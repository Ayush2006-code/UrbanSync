package com.urbansync.service;

import com.urbansync.dao.SettingsDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.exception.NotFoundException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.Records.Setting;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** Administrative settings with per-key validation and typed, defaulted access. */
public class SettingsService {

    /** Typed view of all settings, with safe defaults when a row is missing or invalid. */
    public record Settings(String cityName, double trafficAlertRatio, int readinessTargetPct,
                           int complaintOverdueDays, int baseResponseMinutes) {
    }

    record Rule(double min, double max, boolean integer, int maxLength) {
    }

    static final Map<String, Rule> RULES = Map.of(
            "city_name", new Rule(0, 0, false, 80),
            "traffic_alert_ratio", new Rule(0.50, 1.20, false, 0),
            "readiness_target_pct", new Rule(10, 100, true, 0),
            "complaint_overdue_days", new Rule(1, 60, true, 0),
            "base_response_minutes", new Rule(3, 60, true, 0));

    private final SettingsDao dao;
    private final ActivityService activity;
    private final TransactionManager tx;

    public SettingsService(SettingsDao dao, ActivityService activity, TransactionManager tx) {
        this.dao = dao;
        this.activity = activity;
        this.tx = tx;
    }

    public Settings load(Connection c) throws SQLException {
        Map<String, String> v = dao.values(c);
        return new Settings(
                v.getOrDefault("city_name", "UrbanSync City"),
                parseDouble(v.get("traffic_alert_ratio"), 0.85),
                (int) parseDouble(v.get("readiness_target_pct"), 70),
                (int) parseDouble(v.get("complaint_overdue_days"), 7),
                (int) parseDouble(v.get("base_response_minutes"), 12));
    }

    public Settings load() {
        return tx.read(this::load);
    }

    public List<Setting> list(SessionUser user) {
        AccessPolicy.require(user, Permission.SETTINGS_MANAGE);
        return tx.read(dao::findAll);
    }

    public Setting update(SessionUser user, String key, String rawValue) {
        AccessPolicy.require(user, Permission.SETTINGS_MANAGE);
        Rule rule = RULES.get(key);
        if (rule == null) {
            throw new NotFoundException("Unknown setting.");
        }
        String value = validate(rule, rawValue);
        return tx.inTransaction(c -> {
            Setting before = dao.find(c, key).orElseThrow(() -> new NotFoundException("Unknown setting."));
            dao.update(c, key, value, user.id());
            activity.record(c, user, "SETTING_UPDATED", ActivityService.SETTING, null,
                    key + ": " + before.value() + " -> " + value);
            return dao.find(c, key).orElseThrow();
        });
    }

    static String validate(Rule rule, String raw) {
        if (raw == null || raw.isBlank()) {
            throw ValidationException.forField("value", "A value is required.");
        }
        String value = raw.trim();
        if (rule.maxLength() > 0) {
            if (value.length() > rule.maxLength()) {
                throw ValidationException.forField("value", "Must be at most " + rule.maxLength() + " characters.");
            }
            return value;
        }
        double number;
        try {
            number = Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw ValidationException.forField("value", "Must be a number.");
        }
        if (rule.integer() && number != Math.rint(number)) {
            throw ValidationException.forField("value", "Must be a whole number.");
        }
        if (number < rule.min() || number > rule.max()) {
            throw ValidationException.forField("value", "Must be between " + fmt(rule.min()) + " and " + fmt(rule.max()) + ".");
        }
        return rule.integer() ? String.valueOf((long) number) : String.valueOf(number);
    }

    private static String fmt(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    private static double parseDouble(String s, double def) {
        try {
            return s == null ? def : Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
