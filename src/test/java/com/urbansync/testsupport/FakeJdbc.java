package com.urbansync.testsupport;

import javax.sql.DataSource;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;

/**
 * Recording JDBC fakes (dynamic proxies) for testing transaction handling without a
 * database: every call on the connection is logged so tests can assert that
 * commit/rollback/close happened in the right order.
 */
public final class FakeJdbc {

    public final List<String> calls = new ArrayList<>();
    public boolean autoCommit = true;
    public boolean readOnly;
    public boolean failRollback;
    public int connectionsOpened;

    public Connection connection() {
        connectionsOpened++;
        return (Connection) Proxy.newProxyInstance(FakeJdbc.class.getClassLoader(), new Class<?>[]{Connection.class},
                (p, m, a) -> {
                    String name = m.getName();
                    switch (name) {
                        case "setAutoCommit" -> {
                            autoCommit = (Boolean) a[0];
                            calls.add("setAutoCommit(" + a[0] + ")");
                            return null;
                        }
                        case "getAutoCommit" -> {
                            return autoCommit;
                        }
                        case "setReadOnly" -> {
                            readOnly = (Boolean) a[0];
                            calls.add("setReadOnly(" + a[0] + ")");
                            return null;
                        }
                        case "rollback" -> {
                            calls.add("rollback");
                            if (failRollback) {
                                throw new java.sql.SQLException("rollback failed");
                            }
                            return null;
                        }
                        case "commit", "close" -> {
                            calls.add(name);
                            return null;
                        }
                        case "hashCode" -> {
                            return System.identityHashCode(p);
                        }
                        case "equals" -> {
                            return p == a[0];
                        }
                        default -> {
                            calls.add(name);
                            return null;
                        }
                    }
                });
    }

    public DataSource dataSource() {
        return (DataSource) Proxy.newProxyInstance(FakeJdbc.class.getClassLoader(), new Class<?>[]{DataSource.class},
                (p, m, a) -> switch (m.getName()) {
                    case "getConnection" -> connection();
                    case "hashCode" -> System.identityHashCode(p);
                    case "equals" -> p == a[0];
                    default -> null;
                });
    }

    /** A DataSource that fails the test if anything tries to use the database. */
    public static DataSource unusable() {
        return (DataSource) Proxy.newProxyInstance(FakeJdbc.class.getClassLoader(), new Class<?>[]{DataSource.class},
                (p, m, a) -> {
                    if (m.getName().equals("getConnection")) {
                        throw new AssertionError("The database must not be touched in this test");
                    }
                    return m.getName().equals("hashCode") ? System.identityHashCode(p) : null;
                });
    }

    /** A PreparedStatement that records the setter calls used for parameter binding. */
    public static PreparedStatement recordingStatement(List<String> log) {
        return (PreparedStatement) Proxy.newProxyInstance(FakeJdbc.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class}, (p, m, a) -> {
                    if (m.getName().startsWith("set")) {
                        log.add(m.getName() + "(" + a[0] + "," + (a[1] instanceof java.sql.Timestamp ? "ts" : a[1]) + ")");
                    }
                    return null;
                });
    }
}
