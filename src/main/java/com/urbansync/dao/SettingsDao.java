package com.urbansync.dao;

import com.urbansync.model.Records.Setting;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Persistence for {@code app_settings}. */
public class SettingsDao {

    private static final String SELECT =
            "SELECT setting_key, setting_value, value_type, label, description, updated_at FROM app_settings";

    public List<Setting> findAll(Connection c) throws SQLException {
        return Jdbc.query(c, SELECT + " ORDER BY setting_key", rs -> new Setting(rs.getString("setting_key"),
                rs.getString("setting_value"), rs.getString("value_type"), rs.getString("label"),
                rs.getString("description"), Jdbc.instant(rs, "updated_at")));
    }

    public Map<String, String> values(Connection c) throws SQLException {
        Map<String, String> values = new LinkedHashMap<>();
        Jdbc.query(c, "SELECT setting_key, setting_value FROM app_settings",
                rs -> values.put(rs.getString("setting_key"), rs.getString("setting_value")));
        return values;
    }

    public Optional<Setting> find(Connection c, String key) throws SQLException {
        return findAll(c).stream().filter(s -> s.key().equals(key)).findFirst();
    }

    public void update(Connection c, String key, String value, long userId) throws SQLException {
        Jdbc.update(c, "UPDATE app_settings SET setting_value = ?, updated_by = ? WHERE setting_key = ?",
                value, userId, key);
    }
}
