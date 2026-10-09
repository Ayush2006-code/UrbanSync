package com.urbansync.model;

import java.time.Instant;
import java.util.Map;

/** An application account. The password hash is never included in {@link #toJson()}. */
public class User extends BaseEntity {

    private String email;
    private String passwordHash;
    private String fullName;
    private Role role;
    private String phone;
    private Long homeZoneId;
    private String homeZoneName;
    private boolean active = true;
    private boolean demoAccount;
    private String theme = "system";
    private boolean compactTables;
    private Instant lastLoginAt;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Long getHomeZoneId() {
        return homeZoneId;
    }

    public void setHomeZoneId(Long homeZoneId) {
        this.homeZoneId = homeZoneId;
    }

    public String getHomeZoneName() {
        return homeZoneName;
    }

    public void setHomeZoneName(String homeZoneName) {
        this.homeZoneName = homeZoneName;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isDemoAccount() {
        return demoAccount;
    }

    public void setDemoAccount(boolean demoAccount) {
        this.demoAccount = demoAccount;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public boolean isCompactTables() {
        return compactTables;
    }

    public void setCompactTables(boolean compactTables) {
        this.compactTables = compactTables;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(Instant lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }

    @Override
    public Map<String, Object> toJson() {
        Map<String, Object> json = super.toJson();
        json.put("email", email);
        json.put("fullName", fullName);
        json.put("role", role);
        json.put("roleLabel", role == null ? null : role.label());
        json.put("phone", phone);
        json.put("homeZoneId", homeZoneId);
        json.put("homeZoneName", homeZoneName);
        json.put("active", active);
        json.put("demoAccount", demoAccount);
        json.put("theme", theme);
        json.put("compactTables", compactTables);
        json.put("lastLoginAt", lastLoginAt);
        return json;
    }
}
