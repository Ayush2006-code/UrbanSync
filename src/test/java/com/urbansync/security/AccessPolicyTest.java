package com.urbansync.security;

import com.urbansync.exception.AccessDeniedException;
import com.urbansync.exception.AuthenticationException;
import com.urbansync.model.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccessPolicyTest {

    static SessionUser user(Role role) {
        return new SessionUser(1, role.name().toLowerCase() + "@test", "Test User", role, null, "system");
    }

    @Test
    void residentsCannotReachStaffOperations() {
        for (Permission p : new Permission[]{Permission.DASHBOARD_VIEW, Permission.INCIDENT_VIEW, Permission.RESOURCE_VIEW,
                Permission.TRAFFIC_VIEW, Permission.COMPLAINT_VIEW_ALL, Permission.TWIN_VIEW, Permission.SIMULATION_RUN,
                Permission.ALERT_VIEW_STAFF, Permission.USER_MANAGE, Permission.ACTIVITY_VIEW_OPERATIONAL}) {
            assertFalse(AccessPolicy.allows(Role.RESIDENT, p), "resident must not have " + p);
        }
    }

    @Test
    void residentsCanUseTheirOwnFeatures() {
        assertTrue(AccessPolicy.allows(Role.RESIDENT, Permission.COMPLAINT_SUBMIT));
        assertTrue(AccessPolicy.allows(Role.RESIDENT, Permission.COMPLAINT_VIEW_OWN));
        assertTrue(AccessPolicy.allows(Role.RESIDENT, Permission.ALERT_VIEW_PUBLIC));
        assertTrue(AccessPolicy.allows(Role.RESIDENT, Permission.PROFILE_MANAGE));
    }

    @Test
    void plannersOperateButDoNotAdminister() {
        assertTrue(AccessPolicy.allows(Role.PLANNER, Permission.INCIDENT_CREATE));
        assertTrue(AccessPolicy.allows(Role.PLANNER, Permission.SIMULATION_RUN));
        assertTrue(AccessPolicy.allows(Role.PLANNER, Permission.TRAFFIC_UPDATE));
        assertFalse(AccessPolicy.allows(Role.PLANNER, Permission.RESOURCE_ASSIGN));
        assertFalse(AccessPolicy.allows(Role.PLANNER, Permission.INCIDENT_DELETE));
        assertFalse(AccessPolicy.allows(Role.PLANNER, Permission.USER_MANAGE));
        assertFalse(AccessPolicy.allows(Role.PLANNER, Permission.ACTIVITY_VIEW_ALL));
        assertFalse(AccessPolicy.allows(Role.PLANNER, Permission.COMPLAINT_SUBMIT));
    }

    @Test
    void adminHasEveryStaffPermission() {
        for (Permission p : Permission.values()) {
            if (p == Permission.COMPLAINT_SUBMIT || p == Permission.COMPLAINT_VIEW_OWN) {
                assertFalse(AccessPolicy.allows(Role.ADMIN, p), "complaints are submitted by residents only");
            } else {
                assertTrue(AccessPolicy.allows(Role.ADMIN, p), "admin should have " + p);
            }
        }
    }

    @Test
    void requireDistinguishesUnauthenticatedFromForbidden() {
        assertThrows(AuthenticationException.class, () -> AccessPolicy.require(null, Permission.DASHBOARD_VIEW));
        assertThrows(AccessDeniedException.class, () -> AccessPolicy.require(user(Role.RESIDENT), Permission.DASHBOARD_VIEW));
        SessionUser admin = user(Role.ADMIN);
        assertSame(admin, AccessPolicy.require(admin, Permission.DASHBOARD_VIEW));
    }

    @Test
    void nullRoleOrPermissionIsDenied() {
        assertFalse(AccessPolicy.allows(null, Permission.DASHBOARD_VIEW));
        assertFalse(AccessPolicy.allows(Role.ADMIN, null));
    }
}
