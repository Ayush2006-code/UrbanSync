package com.urbansync.util;

import com.urbansync.exception.ValidationException;
import com.urbansync.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InputTest {

    @Test
    void readsTypedValuesFromJson() {
        Map<String, Object> m = new HashMap<>();
        m.put("email", "  Person@Example.ORG ");
        m.put("n", 5L);
        m.put("d", 2.5);
        m.put("flag", true);
        m.put("sev", "critical");
        Input in = Input.of(m);
        assertEquals("person@example.org", in.email("email", "Email", true));
        assertEquals(5, in.integer("n", "N", true, 1, 10));
        assertEquals(2.5, in.decimal("d", "D", true, 0, 10), 0.0001);
        assertEquals(Boolean.TRUE, in.bool("flag", "Flag", true));
        assertEquals(Severity.CRITICAL, in.enumValue("sev", "Severity", Severity.class, true));
        in.validate();
    }

    @Test
    void readsQueryParameters() {
        Input in = Input.ofParams(Map.of("page", new String[]{"3", "9"}, "openOnly", new String[]{"true"}, "q", new String[]{"  "}));
        assertEquals(3, in.integer("page", "Page", false, 1, 100));
        assertEquals(Boolean.TRUE, in.bool("openOnly", "Open", false));
        assertNull(in.text("q", "Search", false, 50));
        assertFalse(in.has("q"));
    }

    @Test
    void collectsErrorsForEveryInvalidField() {
        Map<String, Object> m = new HashMap<>();
        m.put("n", 50L);
        m.put("email", "not-an-email");
        m.put("text", "x".repeat(11));
        m.put("flag", "maybe");
        Input in = Input.of(m);
        in.integer("n", "N", true, 1, 10);
        in.email("email", "Email", true);
        in.text("text", "Text", true, 10);
        in.bool("flag", "Flag", true);
        in.text("missing", "Missing", true, 10);
        ValidationException e = assertThrows(ValidationException.class, in::validate);
        assertEquals(5, e.getFieldErrors().size());
        assertTrue(e.getFieldErrors().get("missing").contains("required"));
    }

    @Test
    void fractionalNumbersAreNotAcceptedAsIds() {
        Input in = Input.of(Map.of("id", 1.5));
        assertNull(in.id("id", "Id", true));
        assertTrue(in.validator().hasError("id"));
    }

    @Test
    void validatorHelpers() {
        assertTrue(Validator.isEmail("a.b+c@city.gov.in"));
        assertFalse(Validator.isEmail("a@b"));
        assertTrue(Validator.isPhone("+91 98100 00001"));
        assertFalse(Validator.isPhone("call me"));
    }
}
