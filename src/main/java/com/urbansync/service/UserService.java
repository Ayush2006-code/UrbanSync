package com.urbansync.service;

import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.UserDao;
import com.urbansync.dao.ZoneDao;
import com.urbansync.exception.ConflictException;
import com.urbansync.exception.NotFoundException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.Role;
import com.urbansync.model.User;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.PasswordHasher;
import com.urbansync.security.PasswordPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Input;
import com.urbansync.util.Validator;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;

/** Account administration (ADMIN) and self-service profile/preferences (everyone). */
public class UserService {

    private static final Set<String> THEMES = Set.of("system", "light", "dark");

    private final UserDao users;
    private final ZoneDao zones;
    private final PasswordHasher hasher;
    private final ActivityService activity;
    private final TransactionManager tx;

    public UserService(UserDao users, ZoneDao zones, PasswordHasher hasher, ActivityService activity,
                       TransactionManager tx) {
        this.users = users;
        this.zones = zones;
        this.hasher = hasher;
        this.activity = activity;
        this.tx = tx;
    }

    public List<User> list(SessionUser admin) {
        AccessPolicy.require(admin, Permission.USER_MANAGE);
        return tx.read(users::findAll);
    }

    public User create(SessionUser admin, Input in) {
        AccessPolicy.require(admin, Permission.USER_MANAGE);
        User u = new User();
        u.setEmail(in.email("email", "Email", true));
        u.setFullName(in.text("fullName", "Full name", true, 120));
        u.setRole(in.enumValue("role", "Role", Role.class, true));
        u.setPhone(phone(in));
        u.setHomeZoneId(in.id("homeZoneId", "Home zone", false));
        String password = in.secret("password", "Temporary password", true);
        PasswordPolicy.check(password, "password", in.validator());
        in.validate();
        u.setPasswordHash(hasher.hash(password));
        u.setActive(true);
        return tx.inTransaction(c -> {
            if (users.findByEmail(c, u.getEmail()).isPresent()) {
                throw ValidationException.forField("email", "An account with this email already exists.");
            }
            checkZone(c, u.getHomeZoneId());
            long id = users.insert(c, u);
            activity.record(c, admin, "USER_CREATED", ActivityService.USER, id, u.getRole() + " " + u.getEmail());
            return users.findById(c, id).orElseThrow();
        });
    }

    /** Changes a user's role and/or active flag, keeping at least one active administrator. */
    public User updateAccess(SessionUser admin, long userId, Input in) {
        AccessPolicy.require(admin, Permission.USER_MANAGE);
        Role role = in.enumValue("role", "Role", Role.class, true);
        Boolean active = in.bool("active", "Active", true);
        in.validate();
        return tx.inTransaction(c -> {
            User u = users.findById(c, userId).orElseThrow(() -> new NotFoundException("User not found."));
            if (u.getId() == admin.id() && (role != Role.ADMIN || !active)) {
                throw new ConflictException("You cannot remove your own administrator access.");
            }
            boolean losingAdmin = u.getRole() == Role.ADMIN && u.isActive() && (role != Role.ADMIN || !active);
            if (losingAdmin && users.countActiveAdmins(c) <= 1) {
                throw new ConflictException("At least one active administrator is required.");
            }
            users.updateRoleAndActive(c, userId, role, active);
            activity.record(c, admin, "USER_ACCESS_CHANGED", ActivityService.USER, userId,
                    u.getEmail() + ": " + u.getRole() + (u.isActive() ? " active" : " inactive") + " -> " + role
                            + (active ? " active" : " inactive"));
            return users.findById(c, userId).orElseThrow();
        });
    }

    public User profile(SessionUser user) {
        AccessPolicy.require(user, Permission.PROFILE_MANAGE);
        return tx.read(c -> users.findById(c, user.id())).orElseThrow(() -> new NotFoundException("Account not found."));
    }

    public User updateProfile(SessionUser user, Input in) {
        AccessPolicy.require(user, Permission.PROFILE_MANAGE);
        String fullName = in.text("fullName", "Full name", true, 120);
        String phone = phone(in);
        Long zoneId = in.id("homeZoneId", "Home zone", false);
        in.validate();
        return tx.inTransaction(c -> {
            checkZone(c, zoneId);
            users.updateProfile(c, user.id(), fullName, phone, zoneId);
            activity.record(c, user, "PROFILE_UPDATED", ActivityService.USER, user.id(), "Profile details changed");
            return users.findById(c, user.id()).orElseThrow();
        });
    }

    public User updatePreferences(SessionUser user, Input in) {
        AccessPolicy.require(user, Permission.PROFILE_MANAGE);
        String theme = in.text("theme", "Theme", true, 10);
        Boolean compact = in.bool("compactTables", "Compact tables", false);
        if (theme != null && !THEMES.contains(theme)) {
            in.validator().add("theme", "Theme must be system, light or dark.");
        }
        in.validate();
        return tx.inTransaction(c -> {
            users.updatePreferences(c, user.id(), theme, Boolean.TRUE.equals(compact));
            return users.findById(c, user.id()).orElseThrow();
        });
    }

    private void checkZone(Connection c, Long zoneId) throws SQLException {
        if (zoneId != null && !zones.exists(c, zoneId)) {
            throw ValidationException.forField("homeZoneId", "Select a valid zone.");
        }
    }

    private static String phone(Input in) {
        String phone = in.text("phone", "Phone", false, 20);
        if (phone != null && !Validator.isPhone(phone)) {
            in.validator().add("phone", "Enter a valid phone number.");
            return null;
        }
        return phone;
    }
}
