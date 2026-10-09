package com.urbansync.dao;

import com.urbansync.exception.ConflictException;
import com.urbansync.exception.DataAccessException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Owns connection handling and transaction boundaries for the service layer.
 *
 * <ul>
 *   <li>{@link #inTransaction}: auto-commit off; commit on success; rollback on ANY
 *       exception; auto-commit restored and the connection returned to the pool.</li>
 *   <li>{@link #read}: read-only work on a read-only connection.</li>
 * </ul>
 *
 * <p>SQL failures are translated: integrity-constraint violations become
 * {@link ConflictException} (HTTP 409), everything else {@link DataAccessException}
 * (HTTP 500 with a generic message). Application exceptions thrown inside the work
 * (validation, conflicts) still trigger a rollback and are re-thrown unchanged.</p>
 */
public class TransactionManager {

    private static final Logger LOG = Logger.getLogger(TransactionManager.class.getName());

    /** A unit of database work that may throw {@link SQLException}. */
    @FunctionalInterface
    public interface SqlWork<T> {
        T execute(Connection connection) throws SQLException;
    }

    private final DataSource dataSource;

    public TransactionManager(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public <T> T inTransaction(SqlWork<T> work) {
        Connection connection = null;
        boolean previousAutoCommit = true;
        try {
            connection = dataSource.getConnection();
            previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            T result = work.execute(connection);
            connection.commit();
            return result;
        } catch (SQLException e) {
            rollbackQuietly(connection, e);
            throw translate(e);
        } catch (RuntimeException | Error e) {
            rollbackQuietly(connection, e);
            throw e;
        } finally {
            restoreAndClose(connection, previousAutoCommit);
        }
    }

    public <T> T read(SqlWork<T> work) {
        Connection connection = null;
        try {
            connection = dataSource.getConnection();
            connection.setReadOnly(true);
            return work.execute(connection);
        } catch (SQLException e) {
            throw translate(e);
        } finally {
            if (connection != null) {
                try {
                    connection.setReadOnly(false);
                } catch (SQLException ignored) {
                    // The pool resets connection state on return as well.
                }
                closeQuietly(connection);
            }
        }
    }

    static RuntimeException translate(SQLException e) {
        if (e instanceof SQLIntegrityConstraintViolationException) {
            LOG.log(Level.INFO, "Integrity constraint violation: {0}", e.getMessage());
            return new ConflictException("The change conflicts with existing data and was not saved.", e);
        }
        LOG.log(Level.SEVERE, "Database error (SQLState " + e.getSQLState() + ")", e);
        return new DataAccessException(e);
    }

    private static void rollbackQuietly(Connection connection, Throwable original) {
        if (connection == null) {
            return;
        }
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
            LOG.log(Level.SEVERE, "Rollback failed", rollbackFailure);
        }
    }

    private static void restoreAndClose(Connection connection, boolean previousAutoCommit) {
        if (connection == null) {
            return;
        }
        try {
            connection.setAutoCommit(previousAutoCommit);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "Could not restore auto-commit", e);
        }
        closeQuietly(connection);
    }

    private static void closeQuietly(Connection connection) {
        try {
            connection.close();
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "Could not close connection", e);
        }
    }
}
