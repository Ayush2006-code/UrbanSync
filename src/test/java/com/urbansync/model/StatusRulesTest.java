package com.urbansync.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusRulesTest {

    @Test
    void trafficLevelThresholds() {
        assertEquals(TrafficLevel.FREE, TrafficLevel.ofRatio(0.49));
        assertEquals(TrafficLevel.MODERATE, TrafficLevel.ofRatio(0.50));
        assertEquals(TrafficLevel.HEAVY, TrafficLevel.ofRatio(0.70));
        assertEquals(TrafficLevel.SEVERE, TrafficLevel.ofRatio(0.85));
        assertEquals(TrafficLevel.CLOSED, TrafficLevel.classify(0, 1000, RoadEnums.Status.CLOSED));
    }

    @Test
    void restrictedRoadsUseSixtyPercentCapacity() {
        // 1250 vehicles on a 2400 vph road: 52% open, 87% restricted
        assertEquals(TrafficLevel.MODERATE, TrafficLevel.classify(1250, 2400, RoadEnums.Status.OPEN));
        assertEquals(TrafficLevel.SEVERE, TrafficLevel.classify(1250, 2400, RoadEnums.Status.RESTRICTED));
        assertEquals(0.0, TrafficLevel.ratio(100, 1000, RoadEnums.Status.CLOSED));
    }

    @Test
    void incidentLifecycleTransitions() {
        assertTrue(IncidentStatus.REPORTED.canMoveTo(IncidentStatus.ACKNOWLEDGED));
        assertTrue(IncidentStatus.IN_PROGRESS.canMoveTo(IncidentStatus.RESOLVED));
        assertTrue(IncidentStatus.RESOLVED.canMoveTo(IncidentStatus.IN_PROGRESS), "reopen");
        assertFalse(IncidentStatus.CLOSED.canMoveTo(IncidentStatus.REPORTED));
        assertFalse(IncidentStatus.REPORTED.canMoveTo(IncidentStatus.RESOLVED));
        assertTrue(IncidentStatus.CANCELLED.allowedNext().isEmpty());
        for (IncidentStatus s : IncidentStatus.values()) {
            assertFalse(s.canMoveTo(s), "no self transition for " + s);
        }
    }

    @Test
    void complaintLifecycleTransitions() {
        assertTrue(ComplaintEnums.Status.SUBMITTED.canMoveTo(ComplaintEnums.Status.UNDER_REVIEW));
        assertTrue(ComplaintEnums.Status.RESOLVED.canMoveTo(ComplaintEnums.Status.UNDER_REVIEW));
        assertFalse(ComplaintEnums.Status.IN_PROGRESS.canMoveTo(ComplaintEnums.Status.SUBMITTED));
        assertFalse(ComplaintEnums.Status.REJECTED.isOpen());
    }

    @Test
    void severityOrdering() {
        assertTrue(Severity.CRITICAL.rank() > Severity.HIGH.rank());
        assertEquals(10, Severity.CRITICAL.healthWeight());
    }
}
