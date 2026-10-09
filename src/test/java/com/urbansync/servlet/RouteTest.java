package com.urbansync.servlet;

import com.urbansync.exception.NotFoundException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouteTest {

    @Test
    void matchesLiteralAndIdSegments() {
        Route r = Route.of("/12/status");
        assertTrue(r.is("{id}", "status"));
        assertFalse(r.is("{id}", "priority"));
        assertFalse(r.is("{id}"));
        assertEquals(12L, r.id(0));
    }

    @Test
    void emptyPathMatchesRoot() {
        assertTrue(Route.of(null).is());
        assertTrue(Route.of("/").is());
    }

    @Test
    void nonNumericOrHugeIdsDoNotMatch() {
        assertFalse(Route.of("/abc").is("{id}"));
        assertFalse(Route.of("/0").is("{id}"));
        assertFalse(Route.of("/-3").is("{id}"));
        assertFalse(Route.of("/99999999999999999999").is("{id}"));
        assertThrows(NotFoundException.class, () -> Route.of("/abc").id(0));
    }

    @Test
    void nameSegmentsRejectPathTricks() {
        assertTrue(Route.of("/incidents.csv").is("{name}"));
        assertFalse(Route.of("/a b").is("{name}"));
        assertFalse(Route.of("/a%2F").is("{name}"));
    }
}
