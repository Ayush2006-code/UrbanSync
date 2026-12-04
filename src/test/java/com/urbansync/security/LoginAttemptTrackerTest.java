package com.urbansync.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptTrackerTest {

    /** A clock the test can move forward. */
    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T10:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MutableClock clock = new MutableClock();
    private final LoginAttemptTracker tracker =
            new LoginAttemptTracker(3, Duration.ofMinutes(15), Duration.ofMinutes(10), clock);

    @Test
    void locksAfterTheMaximumNumberOfFailures() {
        tracker.recordFailure("a@x.org");
        tracker.recordFailure("a@x.org");
        assertFalse(tracker.isLocked("a@x.org"));
        tracker.recordFailure("A@X.org "); // same account, different case/spacing
        assertTrue(tracker.isLocked("a@x.org"));
        assertEquals(600, tracker.secondsUntilAllowed("a@x.org"));
    }

    @Test
    void lockExpiresAfterTheLockoutPeriod() {
        for (int i = 0; i < 3; i++) {
            tracker.recordFailure("b@x.org");
        }
        clock.now = clock.now.plus(Duration.ofMinutes(10)).plusSeconds(1);
        assertFalse(tracker.isLocked("b@x.org"));
        tracker.recordFailure("b@x.org"); // a new window starts
        assertFalse(tracker.isLocked("b@x.org"));
    }

    @Test
    void successClearsFailures() {
        tracker.recordFailure("c@x.org");
        tracker.recordFailure("c@x.org");
        tracker.recordSuccess("c@x.org");
        tracker.recordFailure("c@x.org");
        tracker.recordFailure("c@x.org");
        assertFalse(tracker.isLocked("c@x.org"));
    }

    @Test
    void failuresOutsideTheWindowDoNotAccumulate() {
        tracker.recordFailure("d@x.org");
        tracker.recordFailure("d@x.org");
        clock.now = clock.now.plus(Duration.ofMinutes(16));
        tracker.recordFailure("d@x.org");
        assertFalse(tracker.isLocked("d@x.org"));
    }

    @Test
    void concurrentFailuresAreAllCounted() throws Exception {
        LoginAttemptTracker t = new LoginAttemptTracker(200, Duration.ofHours(1), Duration.ofMinutes(1), clock);
        Thread[] threads = new Thread[8];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = new Thread(() -> {
                for (int k = 0; k < 25; k++) {
                    t.recordFailure("e@x.org");
                }
            });
            threads[i].start();
        }
        for (Thread th : threads) {
            th.join();
        }
        assertTrue(t.isLocked("e@x.org"), "200 failures from 8 threads must reach the limit exactly");
    }
}
