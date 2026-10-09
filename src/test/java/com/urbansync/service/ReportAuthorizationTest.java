package com.urbansync.service;

import com.urbansync.exception.AccessDeniedException;
import com.urbansync.exception.AuthenticationException;
import com.urbansync.exception.NotFoundException;
import com.urbansync.model.Role;
import com.urbansync.security.SessionUser;
import com.urbansync.service.ReportService.ReportType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportAuthorizationTest {

    static SessionUser user(Role role) {
        return new SessionUser(3, "u@test", "U", role, null, "system");
    }

    @Test
    void residentsMayExportOnlyComplaints() {
        SessionUser resident = user(Role.RESIDENT);
        assertDoesNotThrow(() -> ReportService.authorize(resident, ReportType.COMPLAINTS));
        for (ReportType t : new ReportType[]{ReportType.INCIDENTS, ReportType.RESOURCES, ReportType.ROADS,
                ReportType.ACTIVITY, ReportType.SIMULATIONS}) {
            assertThrows(AccessDeniedException.class, () -> ReportService.authorize(resident, t), t.name());
        }
    }

    @Test
    void staffMayExportOperationalReports() {
        for (ReportType t : ReportType.values()) {
            assertDoesNotThrow(() -> ReportService.authorize(user(Role.PLANNER), t), t.name());
            assertDoesNotThrow(() -> ReportService.authorize(user(Role.ADMIN), t), t.name());
        }
    }

    @Test
    void anonymousExportIsRejected() {
        assertThrows(AuthenticationException.class, () -> ReportService.authorize(null, ReportType.COMPLAINTS));
    }

    @Test
    void reportNamesAreValidated() {
        assertEquals(ReportType.ROADS, ReportType.fromPath("roads"));
        assertThrows(NotFoundException.class, () -> ReportType.fromPath("users"));
        assertThrows(NotFoundException.class, () -> ReportType.fromPath("../web"));
        assertTrue(ReportService.fileName(ReportType.INCIDENTS).matches("urbansync-incidents-\\d{4}-\\d{2}-\\d{2}\\.csv"));
    }
}
