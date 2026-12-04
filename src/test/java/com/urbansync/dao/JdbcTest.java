package com.urbansync.dao;

import com.urbansync.model.Severity;
import com.urbansync.testsupport.FakeJdbc;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JdbcTest {

    @Test
    void parametersAreBoundWithTypedSetters() throws Exception {
        List<String> log = new ArrayList<>();
        Jdbc.bind(FakeJdbc.recordingStatement(log), new Object[]{"text'; DROP TABLE users; --", 7L, 3, 1.5, true,
                null, Severity.HIGH, Instant.parse("2026-01-01T00:00:00Z")});
        assertEquals(List.of("setString(1,text'; DROP TABLE users; --)", "setLong(2,7)", "setInt(3,3)", "setDouble(4,1.5)",
                "setBoolean(5,true)", "setNull(6,0)", "setString(7,HIGH)", "setTimestamp(8,ts)"), log);
    }

    @Test
    void unsupportedParameterTypesFailLoudly() {
        assertThrows(java.sql.SQLException.class, () -> Jdbc.bind(FakeJdbc.recordingStatement(new ArrayList<>()),
                new Object[]{new Object()}));
    }

    @Test
    void likePatternEscapesWildcards() {
        assertEquals("%50\\% off\\_now%", Jdbc.likePattern("50% off_now"));
        assertEquals("%a\\\\b%", Jdbc.likePattern("a\\b"));
    }
}
