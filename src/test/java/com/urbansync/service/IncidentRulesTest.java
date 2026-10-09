package com.urbansync.service;

import com.urbansync.exception.ValidationException;
import com.urbansync.model.Incident;
import com.urbansync.model.IncidentCategory;
import com.urbansync.model.Severity;
import com.urbansync.util.Input;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IncidentRulesTest {

    static Map<String, Object> valid() {
        Map<String, Object> m = new HashMap<>();
        m.put("title", "  Burst pipe on Lane 4  ");
        m.put("description", "Water flooding the road surface.");
        m.put("category", "water");
        m.put("severity", "HIGH");
        m.put("urgency", 4L);
        m.put("affectedPeople", 120L);
        m.put("zoneId", 3L);
        return m;
    }

    @Test
    void validInputIsTrimmedAndConverted() {
        Incident i = IncidentRules.read(Input.of(valid()), true);
        assertEquals("Burst pipe on Lane 4", i.getTitle());
        assertEquals(IncidentCategory.WATER, i.getCategory());
        assertEquals(Severity.HIGH, i.getSeverity());
        assertEquals(4, i.getUrgency());
        assertEquals(3L, i.getZoneId());
        assertNull(i.getRoadId());
    }

    @Test
    void allProblemsAreReportedPerField() {
        Map<String, Object> m = valid();
        m.put("title", "ab");
        m.put("urgency", 9L);
        m.put("severity", "EXTREME");
        m.remove("zoneId");
        m.put("affectedPeople", -5L);
        ValidationException e = assertThrows(ValidationException.class, () -> IncidentRules.read(Input.of(m), true));
        Map<String, String> f = e.getFieldErrors();
        assertTrue(f.containsKey("title"));
        assertTrue(f.containsKey("urgency"));
        assertTrue(f.containsKey("severity"));
        assertTrue(f.containsKey("zoneId"));
        assertTrue(f.containsKey("affectedPeople"));
    }

    @Test
    void editingIgnoresPriorityFields() {
        Map<String, Object> m = valid();
        m.remove("severity");
        m.remove("urgency");
        Incident i = IncidentRules.read(Input.of(m), false);
        assertNull(i.getSeverity());
    }

    @Test
    void wrongTypesAreRejectedNotCrashing() {
        Map<String, Object> m = valid();
        m.put("zoneId", "three");
        m.put("title", 42L);
        ValidationException e = assertThrows(ValidationException.class, () -> IncidentRules.read(Input.of(m), true));
        assertTrue(e.getFieldErrors().containsKey("zoneId"));
        assertTrue(e.getFieldErrors().containsKey("title"));
    }
}
