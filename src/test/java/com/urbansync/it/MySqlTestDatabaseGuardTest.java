package com.urbansync.it;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests (no database) for the guard that stops the MySQL integration tests from resetting
 * anything but a dedicated *_test database. Runs with the normal {@code mvn test}.
 */
class MySqlTestDatabaseGuardTest {

    @Test
    void acceptsDedicatedTestDatabases() {
        assertEquals("urbansync_test", MySqlTestDatabase.requireTestDatabase("jdbc:mysql://localhost:3306/urbansync_test"));
        assertEquals("urbansync_test", MySqlTestDatabase.requireTestDatabase(
                "jdbc:mysql://localhost:3306/urbansync_test?useSSL=false&serverTimezone=UTC"));
        assertEquals("ci_TEST", MySqlTestDatabase.requireTestDatabase("JDBC:MYSQL://db.example:3306/ci_TEST"));
    }

    @Test
    void alwaysRefusesTheRealDatabases() {
        for (String url : new String[] {
                "jdbc:mysql://localhost:3306/urbansync_fresh",
                "jdbc:mysql://localhost:3306/urbansync",
                "jdbc:mysql://localhost:3306/URBANSYNC_FRESH?useSSL=false",
                "jdbc:mysql://localhost/urbansync;foo=bar"}) {
            assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireTestDatabase(url), url);
        }
        assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireTestName("urbansync_fresh"));
        assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireTestName("UrbanSync"));
    }

    @Test
    void refusesNamesThatDoNotEndWithTest() {
        for (String url : new String[] {
                "jdbc:mysql://localhost:3306/urbansync_test_backup",
                "jdbc:mysql://localhost:3306/urbansynctest",
                "jdbc:mysql://localhost:3306/test",
                "jdbc:mysql://localhost:3306/_test",
                "jdbc:mysql://localhost:3306/urbansync_fresh?note=_test",
                "jdbc:mysql://localhost:3306/urbansync_fresh#urbansync_test"}) {
            assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireTestDatabase(url), url);
        }
    }

    @Test
    void failsClosedWhenTheDatabaseCannotBeDetermined() {
        for (String url : new String[] {
                null, "", "   ",
                "jdbc:mysql://localhost:3306",
                "jdbc:mysql://localhost:3306/",
                "jdbc:mysql://localhost:3306/?useSSL=false",
                "jdbc:mariadb://localhost:3306/urbansync_test",
                "jdbc:mysql:loadbalance://h1,h2/urbansync_test",
                "jdbc:mysql://localhost:3306/urbansync%5Ftest",
                "jdbc:mysql://localhost:3306/urbansync_test/extra",
                "jdbc:mysql://localhost:3306/urban-sync_test"}) {
            assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireTestDatabase(url), String.valueOf(url));
        }
    }

    @Test
    void refusesUrlPropertiesThatCouldSelectAnotherDatabase() {
        assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireTestDatabase(
                "jdbc:mysql://localhost:3306/urbansync_test?database=urbansync_fresh"));
        assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireTestDatabase(
                "jdbc:mysql://localhost:3306/urbansync_test?useSSL=false&DBNAME=urbansync"));
    }

    @Test
    void connectedDatabaseMustMatchTheCheckedName() {
        assertDoesNotThrow(() -> MySqlTestDatabase.requireConnectedTo("urbansync_test", "urbansync_test"));
        assertDoesNotThrow(() -> MySqlTestDatabase.requireConnectedTo("URBANSYNC_TEST", "urbansync_test"));
        assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireConnectedTo(null, "urbansync_test"));
        assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireConnectedTo("urbansync_fresh", "urbansync_test"));
        assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireConnectedTo("other_test", "urbansync_test"));
    }

    @Test
    void scriptsMayNotSwitchOrDropADatabase() {
        assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireNoDatabaseSwitch("USE urbansync_fresh"));
        assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireNoDatabaseSwitch("  drop database urbansync"));
        assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireNoDatabaseSwitch("CREATE SCHEMA x"));
        assertDoesNotThrow(() -> MySqlTestDatabase.requireNoDatabaseSwitch("DROP TABLE IF EXISTS alerts"));
        assertDoesNotThrow(() -> MySqlTestDatabase.requireNoDatabaseSwitch("CREATE TEMPORARY TABLE _urbansync_reset_guard (ok TINYINT NOT NULL)"));
    }

    @Test
    void errorMessagesNeverEchoTheUrlOrCredentials() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> MySqlTestDatabase.requireTestDatabase(
                "jdbc:mysql://localhost:3306/urbansync_fresh?user=root&password=s3cret"));
        assertFalse(e.getMessage().contains("s3cret"));
        assertFalse(e.getMessage().contains("root"));
        assertTrue(e.getMessage().contains("Nothing was changed"));
    }

    @Test
    void everyBundledResetScriptPassesTheStatementGuard() throws Exception {
        for (String file : new String[] {"06_reset_demo_data.sql", "01_schema.sql", "02_indexes.sql", "03_seed_data.sql", "04_demo_users.sql"}) {
            String script = java.nio.file.Files.readString(java.nio.file.Path.of("database", file));
            for (String sql : MySqlTestDatabase.statements(script)) {
                assertDoesNotThrow(() -> MySqlTestDatabase.requireNoDatabaseSwitch(sql), file);
            }
        }
    }
}
