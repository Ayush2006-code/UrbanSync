package com.urbansync.dao;

import com.urbansync.model.Role;
import com.urbansync.model.User;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Persistence for {@code users} and {@code password_reset_tokens}. */
public class UserDao implements EntityDao<User> {

    private static final String SELECT = """
            SELECT u.id, u.email, u.password_hash, u.full_name, u.role, u.phone, u.home_zone_id,
                   z.name AS home_zone_name, u.active, u.demo_account, u.theme, u.compact_tables,
                   u.last_login_at, u.created_at
            FROM users u
            LEFT JOIN city_zones z ON z.id = u.home_zone_id
            """;

    public Optional<User> findByEmail(Connection c, String email) throws SQLException {
        return Jdbc.queryOne(c, SELECT + " WHERE u.email = ?", UserDao::map, email);
    }

    @Override
    public Optional<User> findById(Connection c, long id) throws SQLException {
        return Jdbc.queryOne(c, SELECT + " WHERE u.id = ?", UserDao::map, id);
    }

    public List<User> findAll(Connection c) throws SQLException {
        return Jdbc.query(c, SELECT + " ORDER BY u.role, u.full_name", UserDao::map);
    }

    @Override
    public long insert(Connection c, User u) throws SQLException {
        return Jdbc.insert(c, """
                INSERT INTO users (email, password_hash, full_name, role, phone, home_zone_id, active, demo_account)
                VALUES (?, ?, ?, ?, ?, ?, ?, FALSE)
                """, u.getEmail(), u.getPasswordHash(), u.getFullName(), u.getRole(), u.getPhone(),
                u.getHomeZoneId(), u.isActive());
    }

    public void updateProfile(Connection c, long id, String fullName, String phone, Long homeZoneId)
            throws SQLException {
        Jdbc.update(c, "UPDATE users SET full_name = ?, phone = ?, home_zone_id = ? WHERE id = ?",
                fullName, phone, homeZoneId, id);
    }

    public void updatePreferences(Connection c, long id, String theme, boolean compactTables) throws SQLException {
        Jdbc.update(c, "UPDATE users SET theme = ?, compact_tables = ? WHERE id = ?", theme, compactTables, id);
    }

    public void updatePasswordHash(Connection c, long id, String hash) throws SQLException {
        Jdbc.update(c, "UPDATE users SET password_hash = ? WHERE id = ?", hash, id);
    }

    public void updateRoleAndActive(Connection c, long id, Role role, boolean active) throws SQLException {
        Jdbc.update(c, "UPDATE users SET role = ?, active = ? WHERE id = ?", role, active, id);
    }

    public void touchLastLogin(Connection c, long id, Instant when) throws SQLException {
        Jdbc.update(c, "UPDATE users SET last_login_at = ? WHERE id = ?", when, id);
    }

    public long countActiveAdmins(Connection c) throws SQLException {
        return Jdbc.queryLong(c, "SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND active = TRUE");
    }

    // ----- password reset tokens -------------------------------------------------------

    public void insertResetToken(Connection c, long userId, String tokenHash, Instant expiresAt) throws SQLException {
        Jdbc.update(c, "INSERT INTO password_reset_tokens (user_id, token_hash, expires_at) VALUES (?, ?, ?)",
                userId, tokenHash, expiresAt);
    }

    /** Invalidates all unused tokens of a user (on new request, on reset, on password change). */
    public void invalidateResetTokens(Connection c, long userId, Instant now) throws SQLException {
        Jdbc.update(c, "UPDATE password_reset_tokens SET used_at = ? WHERE user_id = ? AND used_at IS NULL",
                now, userId);
    }

    /** Returns {tokenId, userId} for an unused, unexpired token, locking the row. */
    public Optional<long[]> findUsableResetToken(Connection c, String tokenHash, Instant now) throws SQLException {
        return Jdbc.queryOne(c, """
                SELECT id, user_id FROM password_reset_tokens
                WHERE token_hash = ? AND used_at IS NULL AND expires_at > ?
                FOR UPDATE
                """, rs -> new long[]{rs.getLong("id"), rs.getLong("user_id")}, tokenHash, now);
    }

    public void markResetTokenUsed(Connection c, long tokenId, Instant now) throws SQLException {
        Jdbc.update(c, "UPDATE password_reset_tokens SET used_at = ? WHERE id = ?", now, tokenId);
    }

    public void deleteExpiredResetTokens(Connection c, Instant now) throws SQLException {
        Jdbc.update(c, "DELETE FROM password_reset_tokens WHERE expires_at < ?", now);
    }

    static User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setEmail(rs.getString("email"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setFullName(rs.getString("full_name"));
        u.setRole(Jdbc.enumValue(rs, "role", Role.class));
        u.setPhone(rs.getString("phone"));
        u.setHomeZoneId(Jdbc.nullableLong(rs, "home_zone_id"));
        u.setHomeZoneName(rs.getString("home_zone_name"));
        u.setActive(rs.getBoolean("active"));
        u.setDemoAccount(rs.getBoolean("demo_account"));
        u.setTheme(rs.getString("theme"));
        u.setCompactTables(rs.getBoolean("compact_tables"));
        u.setLastLoginAt(Jdbc.instant(rs, "last_login_at"));
        u.setCreatedAt(Jdbc.instant(rs, "created_at"));
        return u;
    }
}
