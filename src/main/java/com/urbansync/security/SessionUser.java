package com.urbansync.security;

import com.urbansync.model.Role;
import com.urbansync.model.User;
import com.urbansync.util.JsonSerializable;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The authenticated principal stored in the {@code HttpSession}. Immutable and
 * serialisable so Tomcat can persist sessions across restarts. Contains no secrets.
 */
public record SessionUser(long id, String email, String fullName, Role role, Long homeZoneId, String theme)
        implements Serializable, JsonSerializable {

    public static SessionUser from(User user) {
        return new SessionUser(user.getId(), user.getEmail(), user.getFullName(), user.getRole(),
                user.getHomeZoneId(), user.getTheme());
    }

    public boolean can(Permission permission) {
        return AccessPolicy.allows(role, permission);
    }

    public boolean isResident() {
        return role == Role.RESIDENT;
    }

    public SessionUser withProfile(String newName, Long newHomeZoneId) {
        return new SessionUser(id, email, newName, role, newHomeZoneId, theme);
    }

    public SessionUser withTheme(String newTheme) {
        return new SessionUser(id, email, fullName, role, homeZoneId, newTheme);
    }

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", id);
        json.put("email", email);
        json.put("fullName", fullName);
        json.put("role", role);
        json.put("roleLabel", role.label());
        json.put("homeZoneId", homeZoneId);
        json.put("theme", theme);
        json.put("homePage", role.homePage());
        json.put("permissions", AccessPolicy.permissionsOf(role));
        return json;
    }
}
