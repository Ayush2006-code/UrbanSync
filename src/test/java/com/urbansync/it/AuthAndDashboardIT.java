package com.urbansync.it;

import com.urbansync.config.AppContext;
import com.urbansync.exception.AuthenticationException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.Role;
import com.urbansync.security.SessionUser;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.urbansync.it.MySqlTestDatabase.ADMIN;
import static com.urbansync.it.MySqlTestDatabase.DEMO_PASSWORD;
import static com.urbansync.it.MySqlTestDatabase.RESIDENT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Authentication against the seeded accounts, and dashboard queries against the seed data. */
class AuthAndDashboardIT {

    static AppContext app;

    @BeforeAll
    static void setUp() throws Exception {
        MySqlTestDatabase.reset();
        app = MySqlTestDatabase.context(false);
    }

    @AfterAll
    static void tearDown() {
        if (app != null) {
            app.close();
        }
    }

    @Test
    void demoAccountsSignInWithTheDocumentedPassword() {
        SessionUser admin = app.auth().login("ADMIN@urbansync.local", DEMO_PASSWORD);
        assertEquals(Role.ADMIN, admin.role());
        assertEquals(Role.RESIDENT, app.auth().login("resident@urbansync.local", DEMO_PASSWORD).role());
        assertThrows(AuthenticationException.class, () -> app.auth().login("admin@urbansync.local", "wrong-password"));
        assertThrows(AuthenticationException.class, () -> app.auth().login("nobody@urbansync.local", DEMO_PASSWORD));
    }

    @Test
    void demoAccountsAreBlockedInProduction() {
        try (AppContext prod = MySqlTestDatabase.context(true)) {
            assertThrows(AuthenticationException.class, () -> prod.auth().login("planner@urbansync.local", DEMO_PASSWORD));
        }
    }

    @Test
    void passwordResetLinkWorksOnce() {
        String link = app.auth().requestPasswordReset("resident2@urbansync.local", "http://localhost:8080/urbansync").orElseThrow();
        String token = link.substring(link.indexOf("token=") + 6);
        app.auth().resetPassword(token, "Brand#NewPass42");
        assertEquals(Role.RESIDENT, app.auth().login("resident2@urbansync.local", "Brand#NewPass42").role());
        assertThrows(ValidationException.class, () -> app.auth().resetPassword(token, "Another#Pass42"));
    }

    @Test
    void unknownEmailGetsNoLinkButNoError() {
        assertTrue(app.auth().requestPasswordReset("ghost@urbansync.local", "http://x").isEmpty());
    }

    @SuppressWarnings("unchecked")
    @Test
    void dashboardMetricsMatchTheSeedData() {
        Map<String, Object> d = app.dashboard().summary(ADMIN, 14);
        Map<String, Object> k = (Map<String, Object>) d.get("kpis");
        assertEquals(10, k.get("activeIncidents"));
        assertEquals(8L, k.get("openComplaints"));
        assertEquals(2L, k.get("overdueComplaints"));
        assertEquals(25, k.get("resourcesTotal"));
        assertEquals(15, k.get("resourcesAvailable"));
        assertEquals(9, ((List<?>) d.get("zones")).size());
        assertEquals(14, ((List<?>) ((Map<String, Object>) d.get("trends")).get("incidentsCreated")).size());
    }

    @Test
    void twinAndPublicInformationLoad() {
        Map<String, Object> twin = app.twin().twin(ADMIN);
        assertEquals(16, ((List<?>) twin.get("roads")).size());
        assertEquals(10, ((List<?>) twin.get("incidents")).size());
        Map<String, Object> pub = app.dashboard().publicInfo(RESIDENT);
        assertEquals(2, ((List<?>) pub.get("roadDisruptions")).size());
    }
}
