package com.urbansync.it;

import com.urbansync.config.AppContext;
import com.urbansync.exception.AccessDeniedException;
import com.urbansync.exception.ConflictException;
import com.urbansync.model.Incident;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.Records.IncidentHistoryEntry;
import com.urbansync.model.Resource;
import com.urbansync.model.ResourceStatus;
import com.urbansync.util.Input;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.urbansync.it.MySqlTestDatabase.ADMIN;
import static com.urbansync.it.MySqlTestDatabase.PLANNER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** End-to-end incident workflow against MySQL: create, prioritise, assign, double-assign, resolve. */
class IncidentWorkflowIT {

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

    @SuppressWarnings("unchecked")
    @Test
    void fullLifecycleKeepsIncidentAndResourceConsistent() {
        Incident created = app.incidents().create(PLANNER, Input.of(Map.of("title", "Integration test fire",
                "description", "Created by IncidentWorkflowIT", "category", "FIRE", "severity", "HIGH", "urgency", 4L,
                "zoneId", 2L, "roadId", 14L)));
        assertTrue(created.getReferenceCode().matches("INC-\\d{5}"));
        assertEquals(IncidentStatus.REPORTED, created.getStatus());

        app.resources().assign(ADMIN, 2, Input.of(Map.of("incidentId", created.getId()))); // AMB-02 is AVAILABLE in the seed
        Map<String, Object> detail = app.incidents().detail(ADMIN, created.getId());
        assertEquals(IncidentStatus.DISPATCHED, ((Incident) detail.get("incident")).getStatus());
        Resource amb = (Resource) app.resources().detail(ADMIN, 2).get("resource");
        assertEquals(ResourceStatus.ASSIGNED, amb.getStatus());
        assertEquals(created.getId(), amb.getCurrentIncidentId());

        // The same unit cannot be assigned twice.
        assertThrows(ConflictException.class, () -> app.resources().assign(ADMIN, 2, Input.of(Map.of("incidentId", 6L))));

        app.incidents().changeStatus(PLANNER, created.getId(), Input.of(Map.of("status", "RESOLVED", "note", "Done")));
        Map<String, Object> after = app.incidents().detail(ADMIN, created.getId());
        Incident resolved = (Incident) after.get("incident");
        assertEquals(IncidentStatus.RESOLVED, resolved.getStatus());
        assertNotNull(resolved.getResolvedAt());
        assertEquals(0, resolved.getActiveAssignments());
        assertEquals(ResourceStatus.AVAILABLE, ((Resource) app.resources().detail(ADMIN, 2).get("resource")).getStatus());

        List<String> actions = ((List<IncidentHistoryEntry>) after.get("history")).stream().map(IncidentHistoryEntry::action).toList();
        assertTrue(actions.containsAll(List.of("CREATED", "RESOURCE_ASSIGNED", "STATUS_CHANGED", "RESOURCE_RELEASED")), actions.toString());
    }

    @Test
    void invalidStatusTransitionIsRejected() {
        assertThrows(ConflictException.class, () -> app.incidents().changeStatus(ADMIN, 12, Input.of(Map.of("status", "REPORTED"))));
    }

    @Test
    void plannerCannotAssignOrDelete() {
        assertThrows(AccessDeniedException.class, () -> app.resources().assign(PLANNER, 4, Input.of(Map.of("incidentId", 6L))));
        assertThrows(AccessDeniedException.class, () -> app.incidents().delete(PLANNER, 9));
    }

    @Test
    void dispatchQueueStartsWithTheCriticalWaitingIncident() {
        Map<String, Object> q = app.incidents().queue(ADMIN);
        assertEquals("INC-00007", ((Incident) q.get("next")).getReferenceCode());
    }

    @Test
    void deletingAnIncidentWithActiveResourcesIsBlocked() {
        assertThrows(ConflictException.class, () -> app.incidents().delete(ADMIN, 1));
    }
}
