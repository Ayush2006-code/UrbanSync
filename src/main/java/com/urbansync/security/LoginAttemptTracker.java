package com.urbansync.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Brute-force protection: after {@code maxFailures} failed logins for the same e-mail
 * within {@code window}, further attempts are refused until {@code lockout} has passed.
 *
 * <p>Thread-safe: many request threads call it concurrently, so state lives in a
 * {@link ConcurrentHashMap} and is replaced atomically with {@code compute}; the
 * per-email state objects are immutable records.</p>
 */
public final class LoginAttemptTracker {

    private record Attempts(int failures, Instant windowStart, Instant lockedUntil) {
    }

    private final int maxFailures;
    private final Duration window;
    private final Duration lockout;
    private final Clock clock;
    private final ConcurrentMap<String, Attempts> attempts = new ConcurrentHashMap<>();

    public LoginAttemptTracker() {
        this(5, Duration.ofMinutes(15), Duration.ofMinutes(15), Clock.systemUTC());
    }

    public LoginAttemptTracker(int maxFailures, Duration window, Duration lockout, Clock clock) {
        this.maxFailures = maxFailures;
        this.window = window;
        this.lockout = lockout;
        this.clock = clock;
    }

    /** Seconds the caller must wait, or 0 when a login attempt is allowed. */
    public long secondsUntilAllowed(String email) {
        Attempts a = attempts.get(key(email));
        if (a == null || a.lockedUntil() == null) {
            return 0;
        }
        long seconds = Duration.between(clock.instant(), a.lockedUntil()).getSeconds();
        return Math.max(0, seconds);
    }

    public boolean isLocked(String email) {
        return secondsUntilAllowed(email) > 0;
    }

    public void recordFailure(String email) {
        Instant now = clock.instant();
        attempts.compute(key(email), (k, current) -> {
            if (current == null || now.isAfter(current.windowStart().plus(window))
                    || (current.lockedUntil() != null && !now.isBefore(current.lockedUntil()))) {
                current = new Attempts(0, now, null);
            }
            int failures = current.failures() + 1;
            Instant lockedUntil = failures >= maxFailures ? now.plus(lockout) : null;
            return new Attempts(failures, current.windowStart(), lockedUntil);
        });
    }

    public void recordSuccess(String email) {
        attempts.remove(key(email));
    }

    private static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
