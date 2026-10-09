package com.urbansync.util;

import com.urbansync.exception.ValidationException;
import com.urbansync.model.User;
import com.urbansync.model.Role;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonTest {

    record Point(int x, String label) {
    }

    @Test
    void writesPrimitivesCollectionsAndRecords() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("n", 3);
        m.put("d", 2.5);
        m.put("whole", 4.0);
        m.put("nan", Double.NaN);
        m.put("b", true);
        m.put("nil", null);
        m.put("e", Role.ADMIN);
        m.put("t", Instant.parse("2026-01-02T03:04:05Z"));
        m.put("list", List.of(new Point(1, "a")));
        assertEquals("{\"n\":3,\"d\":2.5,\"whole\":4,\"nan\":null,\"b\":true,\"nil\":null,\"e\":\"ADMIN\","
                + "\"t\":\"2026-01-02T03:04:05Z\",\"list\":[{\"x\":1,\"label\":\"a\"}]}", Json.stringify(m));
    }

    @Test
    void escapesQuotesControlCharactersAndHtml() {
        assertEquals("\"a\\\"b\\\\c\\n\\u003cscript\\u003e\\u0026\\u0001\"", Json.stringify("a\"b\\c\n<script>&\u0001"));
    }

    @Test
    void userJsonNeverContainsThePasswordHash() {
        User u = new User();
        u.setEmail("a@b.org");
        u.setRole(Role.PLANNER);
        u.setPasswordHash("$2y$12$secret-hash");
        String json = Json.stringify(u);
        assertFalse(json.contains("secret-hash"));
        assertFalse(json.contains("password"));
        assertTrue(json.contains("\"email\":\"a@b.org\""));
    }

    @Test
    void unknownTypesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> Json.stringify(new Object()));
    }

    @Test
    void parserRoundTripsWriterOutput() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("text", "line1\nline2 \"quoted\" ü");
        m.put("n", 42L);
        m.put("x", -1.25);
        m.put("arr", List.of(1L, "two", false));
        assertEquals(m, JsonParser.parse(Json.stringify(m)));
    }

    @Test
    void parserReadsUnicodeEscapes() {
        assertEquals("<é>", JsonParser.parse("\"\\u003c\\u00e9\\u003e\""));
    }

    @Test
    void malformedJsonIsAValidationErrorNotACrash() {
        for (String bad : new String[]{"", "{", "{\"a\":}", "[1,2", "{\"a\":1} extra", "nul", "{'a':1}", "\"\u0001\"", "1e999"}) {
            assertThrows(ValidationException.class, () -> JsonParser.parse(bad), bad);
        }
        assertThrows(ValidationException.class, () -> JsonParser.parseObject("[1]"));
    }

    @Test
    void deeplyNestedInputIsRejected() {
        String deep = "[".repeat(100) + "]".repeat(100);
        assertThrows(ValidationException.class, () -> JsonParser.parse(deep));
    }
}
