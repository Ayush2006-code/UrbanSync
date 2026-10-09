package com.urbansync.service;

import com.urbansync.model.Incident;
import com.urbansync.model.IncidentCategory;
import com.urbansync.model.IncidentStatus;
import com.urbansync.model.Severity;
import com.urbansync.service.IncidentTriage.TriageEntry;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IncidentTriageTest {

    static final Instant T0 = Instant.parse("2026-03-01T08:00:00Z");

    static Incident incident(long id, Severity s, int urgency, int affected, int minutesAgo, IncidentStatus status) {
        Incident i = new Incident();
        i.setId(id);
        i.setReferenceCode(String.format("INC-%05d", id));
        i.setTitle("Incident " + id);
        i.setCategory(IncidentCategory.OTHER);
        i.setSeverity(s);
        i.setUrgency(urgency);
        i.setAffectedPeople(affected);
        i.setStatus(status);
        i.setCreatedAt(T0.minusSeconds(minutesAgo * 60L));
        return i;
    }

    static List<Long> order(List<TriageEntry> entries) {
        return entries.stream().map(e -> e.incident().getId()).toList();
    }

    @Test
    void severityDominatesEverythingElse() {
        List<Incident> list = List.of(
                incident(1, Severity.HIGH, 5, 10_000, 600, IncidentStatus.REPORTED),
                incident(2, Severity.CRITICAL, 1, 0, 1, IncidentStatus.REPORTED),
                incident(3, Severity.LOW, 5, 50_000, 900, IncidentStatus.REPORTED));
        assertEquals(List.of(2L, 1L, 3L), order(IncidentTriage.rank(list, IncidentTriage.ACTIVE, T0)));
    }

    @Test
    void urgencyThenAffectedPeopleThenAgeBreakTies() {
        List<Incident> list = List.of(
                incident(1, Severity.HIGH, 3, 100, 60, IncidentStatus.REPORTED),
                incident(2, Severity.HIGH, 4, 5, 10, IncidentStatus.REPORTED),      // higher urgency wins
                incident(3, Severity.HIGH, 3, 900, 5, IncidentStatus.REPORTED),     // more people than #1
                incident(4, Severity.HIGH, 3, 100, 120, IncidentStatus.REPORTED));  // same as #1 but older
        assertEquals(List.of(2L, 3L, 4L, 1L), order(IncidentTriage.rank(list, IncidentTriage.ACTIVE, T0)));
    }

    @Test
    void identicalIncidentsAreOrderedByIdDeterministically() {
        List<Incident> list = new ArrayList<>();
        for (long id = 10; id >= 1; id--) {
            list.add(incident(id, Severity.MEDIUM, 2, 0, 30, IncidentStatus.REPORTED));
        }
        Collections.shuffle(list, new java.util.Random(42));
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L), order(IncidentTriage.rank(list, IncidentTriage.ACTIVE, T0)));
    }

    @Test
    void dispatchQueueOnlyHoldsIncidentsAwaitingDispatch() {
        List<Incident> list = List.of(
                incident(1, Severity.CRITICAL, 5, 0, 5, IncidentStatus.IN_PROGRESS),
                incident(2, Severity.MEDIUM, 2, 0, 5, IncidentStatus.ACKNOWLEDGED),
                incident(3, Severity.HIGH, 2, 0, 5, IncidentStatus.REPORTED),
                incident(4, Severity.CRITICAL, 5, 0, 5, IncidentStatus.RESOLVED));
        PriorityQueue<Incident> queue = IncidentTriage.buildQueue(list, IncidentTriage.AWAITING_DISPATCH);
        assertEquals(2, queue.size());
        assertEquals(3L, queue.poll().getId());
        assertEquals(2L, queue.poll().getId());
        assertEquals(3L, IncidentTriage.next(list).orElseThrow().getId());
    }

    @Test
    void rankReportsPositionsWaitingTimeAndReason() {
        List<TriageEntry> r = IncidentTriage.rank(List.of(
                incident(7, Severity.CRITICAL, 5, 40, 180, IncidentStatus.REPORTED)), IncidentTriage.ACTIVE, T0);
        assertEquals(1, r.get(0).position());
        assertEquals(180, r.get(0).waitingMinutes());
        assertTrue(r.get(0).reason().startsWith("CRITICAL severity, urgency 5, 40 affected, waiting 3 h"), r.get(0).reason());
    }

    @Test
    void emptyInputGivesEmptyQueue() {
        assertTrue(IncidentTriage.rank(List.of(), IncidentTriage.ACTIVE, T0).isEmpty());
        assertTrue(IncidentTriage.next(List.of()).isEmpty());
    }
}
