package com.urbansync.it;

import com.urbansync.dao.ResourceDao;
import com.urbansync.dao.TransactionManager;
import com.urbansync.exception.ConflictException;
import com.urbansync.exception.DataAccessException;
import com.urbansync.model.ResourceStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Verifies commit/rollback and database constraints with a real MySQL connection. */
class TransactionRollbackIT {

    static final TransactionManager tx = new TransactionManager(MySqlTestDatabase.dataSource());
    static final ResourceDao resources = new ResourceDao();

    @BeforeAll
    static void setUp() throws Exception {
        MySqlTestDatabase.reset();
    }

    @Test
    void failureAfterPartialWorkRollsEverythingBack() throws Exception {
        long before = MySqlTestDatabase.count("SELECT COUNT(*) FROM resource_assignments");
        assertThrows(IllegalStateException.class, () -> tx.inTransaction(c -> {
            resources.insertAssignment(c, 4, 6, 1L);              // AMB-04 -> INC-00006
            resources.updateStatus(c, 4, ResourceStatus.ASSIGNED);
            throw new IllegalStateException("simulated failure after two writes");
        }));
        assertEquals(before, MySqlTestDatabase.count("SELECT COUNT(*) FROM resource_assignments"));
        assertEquals("AVAILABLE", MySqlTestDatabase.text("SELECT status FROM resources WHERE id = 4"));
    }

    @Test
    void databaseRejectsASecondOpenAssignmentForTheSameResource() {
        // AMB-01 (id 1) already has an open assignment in the seed data.
        assertThrows(ConflictException.class, () -> tx.inTransaction(c -> resources.insertAssignment(c, 1, 6, 1L)));
    }

    @Test
    void checkConstraintsAreEnforced() {
        assertThrows(DataAccessException.class, () -> tx.inTransaction(c -> com.urbansync.dao.Jdbc.update(c,
                "UPDATE incidents SET urgency = ? WHERE id = ?", 9, 1)));
    }

    @Test
    void foreignKeysAreEnforced() {
        assertThrows(ConflictException.class, () -> tx.inTransaction(c -> com.urbansync.dao.Jdbc.update(c,
                "UPDATE incidents SET zone_id = ? WHERE id = ?", 999, 1)));
    }

    @Test
    void successfulWorkIsCommitted() throws Exception {
        tx.inTransaction(c -> {
            resources.updateStatus(c, 25, ResourceStatus.MAINTENANCE);
            return null;
        });
        assertEquals("MAINTENANCE", MySqlTestDatabase.text("SELECT status FROM resources WHERE id = 25"));
    }
}
