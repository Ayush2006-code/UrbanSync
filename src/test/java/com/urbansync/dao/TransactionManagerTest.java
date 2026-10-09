package com.urbansync.dao;

import com.urbansync.exception.ConflictException;
import com.urbansync.exception.DataAccessException;
import com.urbansync.exception.ValidationException;
import com.urbansync.testsupport.FakeJdbc;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransactionManagerTest {

    private final FakeJdbc jdbc = new FakeJdbc();
    private final TransactionManager tx = new TransactionManager(jdbc.dataSource());

    @Test
    void successfulWorkIsCommittedAndConnectionReleased() {
        String result = tx.inTransaction(c -> "done");
        assertEquals("done", result);
        assertEquals(List.of("setAutoCommit(false)", "commit", "setAutoCommit(true)", "close"), jdbc.calls);
    }

    @Test
    void applicationExceptionRollsBackAndIsRethrownUnchanged() {
        ValidationException original = new ValidationException("bad input");
        ValidationException thrown = assertThrows(ValidationException.class, () -> tx.inTransaction(c -> {
            throw original;
        }));
        assertSame(original, thrown);
        assertEquals(List.of("setAutoCommit(false)", "rollback", "setAutoCommit(true)", "close"), jdbc.calls);
    }

    @Test
    void sqlExceptionRollsBackAndBecomesGenericDataAccessError() {
        DataAccessException e = assertThrows(DataAccessException.class, () -> tx.inTransaction(c -> {
            throw new SQLException("Table 'x' doesn't exist", "42S02");
        }));
        assertEquals(DataAccessException.USER_MESSAGE, e.getMessage());
        assertFalse(e.getMessage().contains("Table"), "SQL details must not reach the user");
        assertTrue(jdbc.calls.contains("rollback"));
        assertFalse(jdbc.calls.contains("commit"));
        assertTrue(jdbc.calls.contains("close"));
    }

    @Test
    void constraintViolationBecomesConflict() {
        assertThrows(ConflictException.class, () -> tx.inTransaction(c -> {
            throw new SQLIntegrityConstraintViolationException("Duplicate entry '7' for key 'uq_assign_active_resource'");
        }));
        assertTrue(jdbc.calls.contains("rollback"));
    }

    @Test
    void failedRollbackIsRecordedAsSuppressedAndConnectionStillClosed() {
        jdbc.failRollback = true;
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> tx.inTransaction(c -> {
            throw new IllegalStateException("boom");
        }));
        assertEquals(1, e.getSuppressed().length);
        assertTrue(jdbc.calls.contains("close"));
        assertTrue(jdbc.autoCommit, "auto-commit restored even after a failed rollback");
    }

    @Test
    void readUsesReadOnlyConnectionWithoutTransaction() {
        tx.read(c -> 1);
        assertEquals(List.of("setReadOnly(true)", "setReadOnly(false)", "close"), jdbc.calls);
    }

    @Test
    void eachUnitOfWorkGetsItsOwnConnection() {
        tx.read(c -> 1);
        tx.inTransaction(c -> 2);
        assertEquals(2, jdbc.connectionsOpened);
    }
}
