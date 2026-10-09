package com.urbansync.service;

import com.urbansync.dto.Filters.ComplaintFilter;
import com.urbansync.exception.AccessDeniedException;
import com.urbansync.model.Complaint;
import com.urbansync.model.Role;
import com.urbansync.security.SessionUser;
import com.urbansync.util.Input;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComplaintAccessTest {

    static SessionUser user(long id, Role role) {
        return new SessionUser(id, "u" + id + "@test", "User " + id, role, null, "system");
    }

    static Complaint ownedBy(long residentId) {
        Complaint c = new Complaint();
        c.setId(1);
        c.setResidentId(residentId);
        return c;
    }

    @Test
    void residentFilterIsAlwaysForcedToTheirOwnId() {
        ComplaintFilter requested = ComplaintFilter.from(Input.ofParams(Map.of("q", new String[]{"water"},
                "residentId", new String[]{"4"}))); // a crafted parameter is ignored by the parser
        ComplaintFilter scoped = ComplaintService.scopeFilter(user(3, Role.RESIDENT), requested);
        assertEquals(3L, scoped.residentId());
        assertEquals("water", scoped.q());
    }

    @Test
    void staffFilterIsNotRestricted() {
        ComplaintFilter requested = ComplaintFilter.from(Input.ofParams(Map.of()));
        assertSame(requested, ComplaintService.scopeFilter(user(1, Role.ADMIN), requested));
        assertNull(ComplaintService.scopeFilter(user(2, Role.PLANNER), requested).residentId());
    }

    @Test
    void residentsCanOnlyViewTheirOwnComplaints() {
        assertTrue(ComplaintService.canView(user(3, Role.RESIDENT), ownedBy(3)));
        assertFalse(ComplaintService.canView(user(3, Role.RESIDENT), ownedBy(4)));
        assertTrue(ComplaintService.canView(user(2, Role.PLANNER), ownedBy(4)));
        assertTrue(ComplaintService.canView(user(1, Role.ADMIN), ownedBy(4)));
    }

    @Test
    void unknownRoleCombinationIsDenied() {
        // A user object without complaint permissions (simulated by a null-role guard) must not get a filter.
        SessionUser noRole = new SessionUser(5, "x@test", "X", null, null, "system");
        org.junit.jupiter.api.Assertions.assertThrows(AccessDeniedException.class,
                () -> ComplaintService.scopeFilter(noRole, ComplaintFilter.from(Input.ofParams(Map.of()))));
    }
}
