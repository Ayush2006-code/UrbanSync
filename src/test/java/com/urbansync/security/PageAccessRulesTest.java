package com.urbansync.security;

import com.urbansync.model.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageAccessRulesTest {

    @Test
    void residentPagesAreForResidentsOnly() {
        assertTrue(PageAccessRules.canOpen(Role.RESIDENT, "/app/resident/home.html"));
        assertFalse(PageAccessRules.canOpen(Role.ADMIN, "/app/resident/complaints.html"));
        assertFalse(PageAccessRules.canOpen(Role.RESIDENT, "/app/dashboard.html"));
        assertFalse(PageAccessRules.canOpen(Role.RESIDENT, "/app/incidents.html"));
    }

    @Test
    void administrationPagesAreForAdminsOnly() {
        assertTrue(PageAccessRules.canOpen(Role.ADMIN, "/app/users.html"));
        assertFalse(PageAccessRules.canOpen(Role.PLANNER, "/app/users.html"));
        assertFalse(PageAccessRules.canOpen(Role.PLANNER, "/app/settings.html"));
        assertTrue(PageAccessRules.canOpen(Role.PLANNER, "/app/simulations.html"));
    }

    @Test
    void sharedPagesAreOpenToEveryRole() {
        for (Role r : Role.values()) {
            assertTrue(PageAccessRules.canOpen(r, "/app/profile.html"));
            assertTrue(PageAccessRules.canOpen(r, "/app/alerts.html"));
        }
    }

    @Test
    void unknownPagesAreNotListed() {
        assertNull(PageAccessRules.allowedRoles("/app/secret.html"));
        assertFalse(PageAccessRules.isKnownPage("/app/../WEB-INF/web.xml"));
    }

    @Test
    void everyRoleHomePageIsOpenToThatRole() {
        for (Role r : Role.values()) {
            assertTrue(PageAccessRules.canOpen(r, "/" + r.homePage()), r + " home page");
        }
    }
}
