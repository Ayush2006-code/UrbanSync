package com.urbansync.service;

import com.urbansync.dao.TransactionManager;
import com.urbansync.dao.UserDao;
import com.urbansync.exception.AuthenticationException;
import com.urbansync.exception.NotFoundException;
import com.urbansync.exception.RateLimitedException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.User;
import com.urbansync.security.AccessPolicy;
import com.urbansync.security.LoginAttemptTracker;
import com.urbansync.security.PasswordHasher;
import com.urbansync.security.PasswordPolicy;
import com.urbansync.security.Permission;
import com.urbansync.security.SecurityTokens;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Validator;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Login, password change and the forgot-password flow.
 *
 * <p>Forgot-password behaviour (documented in README): a request always gets the same
 * generic answer. If the account exists, a single-use token valid for 30 minutes is
 * created and only its SHA-256 hash is stored. Because the project ships without an
 * e-mail service, the reset link is delivered by (a) the server log when running in
 * {@code development} mode, or (b) an administrator, who can generate a link for any
 * user from the Users page.</p>
 */
public class AuthService {

    private static final Logger LOG = Logger.getLogger(AuthService.class.getName());
    public static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(30);

    private final UserDao users;
    private final PasswordHasher hasher;
    private final LoginAttemptTracker loginAttempts;
    private final LoginAttemptTracker resetRequests;
    private final ActivityService activity;
    private final TransactionManager tx;
    private final boolean production;
    private final Clock clock;

    public AuthService(UserDao users, PasswordHasher hasher, LoginAttemptTracker loginAttempts,
                       ActivityService activity, TransactionManager tx, boolean production, Clock clock) {
        this.users = users;
        this.hasher = hasher;
        this.loginAttempts = loginAttempts;
        this.resetRequests = new LoginAttemptTracker(5, Duration.ofMinutes(15), Duration.ofMinutes(15), clock);
        this.activity = activity;
        this.tx = tx;
        this.production = production;
        this.clock = clock;
    }

    public SessionUser login(String email, String password) {
        Validator v = new Validator();
        v.check(email != null && !email.isBlank(), "email", "Email is required.");
        v.check(password != null && !password.isEmpty(), "password", "Password is required.");
        v.throwIfInvalid();

        long wait = loginAttempts.secondsUntilAllowed(email);
        if (wait > 0) {
            throw new RateLimitedException("Too many failed sign-in attempts. Try again in "
                    + Math.max(1, (wait + 59) / 60) + " minute(s).");
        }

        Optional<User> found = tx.read(c -> users.findByEmail(c, email.trim().toLowerCase()));
        if (found.isEmpty()) {
            hasher.burnTime(password); // same cost as a real check: no user enumeration by timing
        }
        boolean valid = found.isPresent() && hasher.verify(password, found.get().getPasswordHash());
        if (!valid || !found.get().isActive()) {
            loginAttempts.recordFailure(email);
            activity.recordStandalone(null, "LOGIN_FAILED", ActivityService.AUTH, null,
                    "Failed sign-in for " + maskEmail(email));
            throw new AuthenticationException("Invalid email or password.");
        }
        User user = found.get();
        if (production && user.isDemoAccount()) {
            throw new AuthenticationException("Demo accounts are disabled in production.");
        }
        loginAttempts.recordSuccess(email);
        SessionUser sessionUser = SessionUser.from(user);
        tx.inTransaction(c -> {
            users.touchLastLogin(c, user.getId(), clock.instant());
            activity.record(c, sessionUser, "LOGIN", ActivityService.AUTH, user.getId(), "Signed in");
            return null;
        });
        return sessionUser;
    }

    public void logout(SessionUser user) {
        if (user != null) {
            activity.recordStandalone(user, "LOGOUT", ActivityService.AUTH, user.id(), "Signed out");
        }
    }

    public void changePassword(SessionUser user, String currentPassword, String newPassword) {
        AccessPolicy.require(user, Permission.PROFILE_MANAGE);
        Validator v = new Validator();
        v.check(currentPassword != null && !currentPassword.isEmpty(), "currentPassword", "Current password is required.");
        v.check(newPassword != null && !newPassword.isEmpty(), "newPassword", "New password is required.");
        PasswordPolicy.check(newPassword, "newPassword", v);
        if (newPassword != null && newPassword.equals(currentPassword)) {
            v.add("newPassword", "The new password must differ from the current one.");
        }
        v.throwIfInvalid();
        tx.inTransaction(c -> {
            User u = users.findById(c, user.id()).orElseThrow(() -> new NotFoundException("Account not found."));
            if (!hasher.verify(currentPassword, u.getPasswordHash())) {
                throw ValidationException.forField("currentPassword", "The current password is incorrect.");
            }
            users.updatePasswordHash(c, u.getId(), hasher.hash(newPassword));
            users.invalidateResetTokens(c, u.getId(), clock.instant());
            activity.record(c, user, "PASSWORD_CHANGED", ActivityService.USER, u.getId(), "Password changed");
            return null;
        });
    }

    /**
     * Starts a reset. Returns the link when one was created (callers must NOT show it to the
     * requester; it is logged in development mode only). Always behaves the same for unknown emails.
     */
    public Optional<String> requestPasswordReset(String email, String baseUrl) {
        if (email == null || !Validator.isEmail(email.trim().toLowerCase())) {
            throw ValidationException.forField("email", "Enter a valid email address.");
        }
        String normalised = email.trim().toLowerCase();
        if (resetRequests.isLocked(normalised)) {
            return Optional.empty(); // silently throttled; same response as success
        }
        resetRequests.recordFailure(normalised);
        Optional<String> link = tx.inTransaction(c -> {
            Optional<User> user = users.findByEmail(c, normalised).filter(User::isActive);
            if (user.isEmpty()) {
                return Optional.<String>empty();
            }
            Instant now = clock.instant();
            users.deleteExpiredResetTokens(c, now);
            users.invalidateResetTokens(c, user.get().getId(), now);
            String token = SecurityTokens.newToken();
            users.insertResetToken(c, user.get().getId(), SecurityTokens.sha256Hex(token), now.plus(RESET_TOKEN_TTL));
            activity.record(c, SessionUser.from(user.get()), "PASSWORD_RESET_REQUESTED", ActivityService.USER,
                    user.get().getId(), "Reset link requested");
            return Optional.of(baseUrl + "/reset-password.html?token=" + token);
        });
        if (link.isPresent()) {
            if (production) {
                LOG.info("Password reset requested for " + maskEmail(normalised)
                        + " (link not logged in production; an administrator can issue one).");
            } else {
                LOG.info("[DEVELOPMENT] Password reset link for " + normalised + ": " + link.get());
            }
        }
        return link;
    }

    /** Admin-issued reset link for a user (shown once to the administrator). */
    public String adminCreateResetLink(SessionUser admin, long userId, String baseUrl) {
        AccessPolicy.require(admin, Permission.USER_MANAGE);
        return tx.inTransaction(c -> {
            User user = users.findById(c, userId).orElseThrow(() -> new NotFoundException("User not found."));
            Instant now = clock.instant();
            users.invalidateResetTokens(c, userId, now);
            String token = SecurityTokens.newToken();
            users.insertResetToken(c, userId, SecurityTokens.sha256Hex(token), now.plus(RESET_TOKEN_TTL));
            activity.record(c, admin, "PASSWORD_RESET_LINK_ISSUED", ActivityService.USER, userId,
                    "Reset link issued for " + user.getEmail());
            return baseUrl + "/reset-password.html?token=" + token;
        });
    }

    public void resetPassword(String token, String newPassword) {
        Validator v = new Validator();
        v.check(token != null && token.matches("[A-Za-z0-9_-]{20,100}"), "token", "This reset link is invalid or has expired.");
        v.check(newPassword != null && !newPassword.isEmpty(), "newPassword", "New password is required.");
        PasswordPolicy.check(newPassword, "newPassword", v);
        v.throwIfInvalid();
        String email = tx.inTransaction(c -> {
            Instant now = clock.instant();
            long[] row = users.findUsableResetToken(c, SecurityTokens.sha256Hex(token), now)
                    .orElseThrow(() -> ValidationException.forField("token", "This reset link is invalid or has expired."));
            User user = users.findById(c, row[1]).filter(User::isActive)
                    .orElseThrow(() -> ValidationException.forField("token", "This reset link is invalid or has expired."));
            users.updatePasswordHash(c, user.getId(), hasher.hash(newPassword));
            users.markResetTokenUsed(c, row[0], now);
            users.invalidateResetTokens(c, user.getId(), now);
            activity.record(c, SessionUser.from(user), "PASSWORD_RESET", ActivityService.USER, user.getId(),
                    "Password reset with link");
            return user.getEmail();
        });
        loginAttempts.recordSuccess(email); // a successful reset lifts any sign-in lockout
    }

    static String maskEmail(String email) {
        if (email == null) {
            return "(none)";
        }
        String e = email.trim();
        int at = e.indexOf('@');
        if (at <= 1) {
            return "***" + (at >= 0 ? e.substring(at) : "");
        }
        return e.charAt(0) + "***" + e.substring(at);
    }
}
