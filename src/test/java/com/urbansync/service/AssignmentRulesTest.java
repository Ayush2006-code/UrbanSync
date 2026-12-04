package com.urbansync.service;

import com.urbansync.exception.ConflictException;
import com.urbansync.exception.ValidationException;
import com.urbansync.model.Incident;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.Records.Assignment;
import com.urbansync.model.Resource;
import com.urbansync.model.ResourceStatus;
import com.urbansync.model.ResourceType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssignmentRulesTest {

    static Resource resource(ResourceStatus status) {
        Resource r = new Resource();
        r.setId(9);
        r.setCode("AMB-09");
        r.setResourceType(ResourceType.AMBULANCE);
        r.setStatus(status);
        r.setCurrentIncidentRef(status == ResourceStatus.ASSIGNED ? "INC-00001" : null);
        return r;
    }

    static Incident incident(IncidentStatus status) {
        Incident i = new Incident();
        i.setId(5);
        i.setReferenceCode("INC-00005");
        i.setStatus(status);
        return i;
    }

    static Assignment open() {
        return new Assignment(1, 9, "AMB-09", "Ambulance", ResourceType.AMBULANCE, 1, "INC-00001", "Fire",
                Instant.now(), "Admin", null, null, null);
    }

    @Test
    void availableResourceCanBeAssignedToActiveIncident() {
        assertDoesNotThrow(() -> AssignmentRules.checkAssignable(resource(ResourceStatus.AVAILABLE),
                incident(IncidentStatus.REPORTED), Optional.empty()));
    }

    @Test
    void doubleAssignmentIsRejected() {
        ConflictException e = assertThrows(ConflictException.class, () -> AssignmentRules.checkAssignable(
                resource(ResourceStatus.AVAILABLE), incident(IncidentStatus.REPORTED), Optional.of(open())));
        assertTrue(e.getMessage().contains("INC-00001"));
    }

    @Test
    void unavailableResourcesAreRejected() {
        for (ResourceStatus s : new ResourceStatus[]{ResourceStatus.ASSIGNED, ResourceStatus.MAINTENANCE, ResourceStatus.OFFLINE}) {
            assertThrows(ConflictException.class, () -> AssignmentRules.checkAssignable(resource(s),
                    incident(IncidentStatus.ACKNOWLEDGED), Optional.empty()), s.name());
        }
    }

    @Test
    void closedIncidentsCannotReceiveResources() {
        for (IncidentStatus s : new IncidentStatus[]{IncidentStatus.RESOLVED, IncidentStatus.CLOSED, IncidentStatus.CANCELLED}) {
            assertThrows(ConflictException.class, () -> AssignmentRules.checkAssignable(
                    resource(ResourceStatus.AVAILABLE), incident(s), Optional.empty()), s.name());
        }
    }

    @Test
    void firstAssignmentMovesWaitingIncidentToDispatched() {
        assertEquals(IncidentStatus.DISPATCHED, AssignmentRules.statusAfterAssignment(IncidentStatus.REPORTED));
        assertEquals(IncidentStatus.DISPATCHED, AssignmentRules.statusAfterAssignment(IncidentStatus.ACKNOWLEDGED));
        assertEquals(IncidentStatus.IN_PROGRESS, AssignmentRules.statusAfterAssignment(IncidentStatus.IN_PROGRESS));
    }

    @Test
    void assignedStatusCannotBeSetManually() {
        assertThrows(ValidationException.class, () -> AssignmentRules.checkManualStatusChange(
                resource(ResourceStatus.AVAILABLE), ResourceStatus.ASSIGNED));
        assertThrows(ConflictException.class, () -> AssignmentRules.checkManualStatusChange(
                resource(ResourceStatus.ASSIGNED), ResourceStatus.MAINTENANCE));
        assertDoesNotThrow(() -> AssignmentRules.checkManualStatusChange(
                resource(ResourceStatus.AVAILABLE), ResourceStatus.MAINTENANCE));
    }
}
