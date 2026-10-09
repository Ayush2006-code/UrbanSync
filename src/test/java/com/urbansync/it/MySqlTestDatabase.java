package com.urbansync.it;

import com.urbansync.config.AppConfig;
import com.urbansync.config.AppContext;
import com.urbansync.model.Role;
import com.urbansync.security.SessionUser;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Shared setup for the MySQL integration tests (*IT, run with {@code mvn verify -Pintegration}).
 *
 * <p>Requires a DEDICATED test database whose name starts with "urbansync" (for example
 * {@code urbansync_test}) and these environment variables:</p>
 * <pre>
 *   URBANSYNC_TEST_DB_URL       jdbc:mysql://localhost:3306/urbansync_test
 *   URBANSYNC_TEST_DB_USER      a user with CREATE, DROP, INDEX and data privileges on that database
 *   URBANSYNC_TEST_DB_PASSWORD
 * </pre>
 * Every call to {@link #reset()} drops and recreates the UrbanSync tables from the real
 * scripts in {@code database/}, so the tests also verify those scripts. If the variables are
 * missing the tests FAIL with an explanation — they are never silently skipped.
 *
 * <p><b>Safety guard (fails closed).</b> The database named in {@code URBANSYNC_TEST_DB_URL}
 * must end with {@code _test}; {@code urbansync} and {@code urbansync_fresh} are always refused,
 * as is any URL whose database cannot be read unambiguously. {@link #dataSource()} checks the
 * URL before any connection is opened, and {@link #reset()} also asks the open connection which
 * database it is in ({@code SELECT DATABASE()}) before running a single statement. Error
 * messages name the database only, never the URL, user or password.</p>
 */
public final class MySqlTestDatabase {

    public static final String DEMO_PASSWORD = "UrbanSync#Demo2026";
    public static final SessionUser ADMIN = new SessionUser(1, "admin@urbansync.local", "Aarav Mehta", Role.ADMIN, 8L, "system");
    public static final SessionUser PLANNER = new SessionUser(2, "planner@urbansync.local", "Priya Sharma", Role.PLANNER, 5L, "system");
    public static final SessionUser RESIDENT = new SessionUser(3, "resident@urbansync.local", "Rohan Verma", Role.RESIDENT, 1L, "system");
    public static final SessionUser RESIDENT_2 = new SessionUser(4, "resident2@urbansync.local", "Ananya Iyer", Role.RESIDENT, 4L, "system");

    private MySqlTestDatabase() {
    }

    static String env(String name) {
        String v = System.getenv(name);
        if (v == null || v.isBlank()) {
            v = System.getProperty(name);
        }
        if (v == null || v.isBlank()) {
            throw new IllegalStateException("Integration tests need " + name + ". Set URBANSYNC_TEST_DB_URL, "
                    + "URBANSYNC_TEST_DB_USER and URBANSYNC_TEST_DB_PASSWORD for a dedicated test database "
                    + "(see docs/testing.md). These tests were NOT run.");
        }
        return v;
    }

    /** Database names that must never be used by these tests, whatever their suffix rules say. */
    static final Set<String> PROTECTED_DATABASES = Set.of("urbansync", "urbansync_fresh");
    static final String REQUIRED_SUFFIX = "_test";
    private static final String MYSQL_PREFIX = "jdbc:mysql://";
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_]+");
    /** URL properties that could select a database other than the one in the path. */
    private static final Set<String> DATABASE_SELECTING_PROPERTIES = Set.of("database", "dbname", "db", "schema");
    private static final Pattern DATABASE_SWITCH = Pattern.compile(
            "^\\s*(USE\\s|(CREATE|DROP|ALTER)\\s+(DATABASE|SCHEMA)\\b)", Pattern.CASE_INSENSITIVE);

    /**
     * Returns the database name from a MySQL JDBC URL if, and only if, it is a dedicated test
     * database (name ends with {@code _test}, not protected). Anything else throws: an unreadable
     * URL, no database, unusual characters, or a property that could choose another database.
     */
    static String requireTestDatabase(String jdbcUrl) {
        if (jdbcUrl == null || jdbcUrl.isBlank()) {
            throw refused("no URBANSYNC_TEST_DB_URL is set");
        }
        String url = jdbcUrl.trim();
        if (!url.toLowerCase(Locale.ROOT).startsWith(MYSQL_PREFIX)) {
            throw refused("URBANSYNC_TEST_DB_URL is not a plain jdbc:mysql:// URL, so the database cannot be checked");
        }
        String rest = url.substring(MYSQL_PREFIX.length());
        int slash = rest.indexOf('/');
        if (slash < 0) {
            throw refused("URBANSYNC_TEST_DB_URL names no database");
        }
        String afterSlash = rest.substring(slash + 1);
        int end = afterSlash.length();
        for (char stop : new char[] {'?', ';', '#'}) {
            int i = afterSlash.indexOf(stop);
            if (i >= 0 && i < end) {
                end = i;
            }
        }
        String name = afterSlash.substring(0, end);
        String query = end < afterSlash.length() ? afterSlash.substring(end + 1) : "";
        if (name.isEmpty()) {
            throw refused("URBANSYNC_TEST_DB_URL names no database");
        }
        if (!SAFE_NAME.matcher(name).matches()) {
            throw refused("the database name in URBANSYNC_TEST_DB_URL contains characters that cannot be checked safely");
        }
        for (String pair : query.split("[&;]")) {
            String key = pair.contains("=") ? pair.substring(0, pair.indexOf('=')) : pair;
            if (DATABASE_SELECTING_PROPERTIES.contains(key.trim().toLowerCase(Locale.ROOT))) {
                throw refused("URBANSYNC_TEST_DB_URL sets a '" + key.trim() + "' property that could select another database");
            }
        }
        requireTestName(name);
        return name;
    }

    /** Checks a bare database name: never a protected database, and it must end with _test. */
    static void requireTestName(String name) {
        if (name == null || name.isBlank()) {
            throw refused("the database name could not be determined");
        }
        String lower = name.toLowerCase(Locale.ROOT);
        if (PROTECTED_DATABASES.contains(lower)) {
            throw refused("'" + name + "' is a protected UrbanSync database and is never reset by tests");
        }
        if (!lower.endsWith(REQUIRED_SUFFIX) || lower.length() == REQUIRED_SUFFIX.length()) {
            throw refused("database '" + name + "' does not end with \"" + REQUIRED_SUFFIX + "\"");
        }
    }

    /** The open connection must be inside the checked test database (MySQL names compared case-insensitively). */
    static void requireConnectedTo(String connectedDatabase, String expected) {
        requireTestName(connectedDatabase);
        if (!connectedDatabase.equalsIgnoreCase(expected)) {
            throw refused("the connection is in database '" + connectedDatabase + "', not '" + expected + "'");
        }
    }

    /** A reset script must never switch, create, alter or drop a whole database. */
    static void requireNoDatabaseSwitch(String statement) {
        if (DATABASE_SWITCH.matcher(statement).find()) {
            throw refused("a reset script tried to switch, create, alter or drop a database");
        }
    }

    private static IllegalStateException refused(String reason) {
        return new IllegalStateException("Refusing to use the integration-test database: " + reason
                + ". Point URBANSYNC_TEST_DB_URL at a dedicated database whose name ends with \"" + REQUIRED_SUFFIX
                + "\" (for example urbansync_test). Nothing was changed.");
    }

    /** Simple non-pooled DataSource for tests. Refuses any database that is not a dedicated *_test database. */
    public static DataSource dataSource() {
        String url = env("URBANSYNC_TEST_DB_URL");
        requireTestDatabase(url);
        String user = env("URBANSYNC_TEST_DB_USER");
        String password = env("URBANSYNC_TEST_DB_PASSWORD");
        return new DataSource() {
            @Override
            public Connection getConnection() throws SQLException {
                return DriverManager.getConnection(url, user, password);
            }

            @Override
            public Connection getConnection(String u, String p) throws SQLException {
                return DriverManager.getConnection(url, u, p);
            }

            @Override
            public PrintWriter getLogWriter() {
                return null;
            }

            @Override
            public void setLogWriter(PrintWriter out) {
            }

            @Override
            public void setLoginTimeout(int seconds) {
            }

            @Override
            public int getLoginTimeout() {
                return 0;
            }

            @Override
            public Logger getParentLogger() throws SQLFeatureNotSupportedException {
                throw new SQLFeatureNotSupportedException();
            }

            @Override
            public <T> T unwrap(Class<T> iface) throws SQLException {
                throw new SQLException("not a wrapper");
            }

            @Override
            public boolean isWrapperFor(Class<?> iface) {
                return false;
            }
        };
    }

    /**
     * Drops the UrbanSync tables and reloads schema, indexes, seed data and demo users — only in a
     * verified *_test database. All scripts are read and checked before anything is executed.
     */
    public static void reset() throws Exception {
        String expected = requireTestDatabase(env("URBANSYNC_TEST_DB_URL"));
        List<String> all = new ArrayList<>();
        for (String file : List.of("06_reset_demo_data.sql", "01_schema.sql", "02_indexes.sql", "03_seed_data.sql",
                "04_demo_users.sql")) {
            for (String sql : statements(Files.readString(Path.of("database", file), StandardCharsets.UTF_8))) {
                requireNoDatabaseSwitch(sql);
                all.add(sql);
            }
        }
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            String connected;
            try (var rs = st.executeQuery("SELECT DATABASE()")) {
                connected = rs.next() ? rs.getString(1) : null;
            }
            requireConnectedTo(connected, expected);
            for (String sql : all) {
                st.execute(sql);
            }
        }
    }

    public static AppContext context(boolean production) {
        AppConfig config = AppConfig.load(name -> switch (name) {
            case "URBANSYNC_DB_URL" -> "jdbc:mysql://unused/urbansync";
            case "URBANSYNC_DB_USER" -> "unused";
            case "URBANSYNC_DB_PASSWORD" -> "unused";
            case "URBANSYNC_ENV" -> production ? "production" : "development";
            default -> null;
        }, name -> null);
        return new AppContext(config, dataSource(), 4, null);
    }

    public static long count(String sql) throws SQLException {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement();
             var rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    public static String text(String sql) throws SQLException {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement();
             var rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    /** Splits a SQL script into statements (respects quotes, drops comment lines and client commands). */
    static List<String> statements(String script) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        char quote = 0;
        String[] lines = script.split("\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (quote == 0 && (trimmed.startsWith("--") || trimmed.toUpperCase().startsWith("SOURCE "))) {
                continue;
            }
            for (int i = 0; i < line.length(); i++) {
                char ch = line.charAt(i);
                cur.append(ch);
                if (quote != 0) {
                    if (ch == '\\') {
                        if (i + 1 < line.length()) {
                            cur.append(line.charAt(++i));
                        }
                    } else if (ch == quote) {
                        if (i + 1 < line.length() && line.charAt(i + 1) == quote) {
                            cur.append(line.charAt(++i));
                        } else {
                            quote = 0;
                        }
                    }
                } else if (ch == '\'' || ch == '"') {
                    quote = ch;
                } else if (ch == ';') {
                    cur.setLength(cur.length() - 1);
                    if (!cur.toString().isBlank()) {
                        out.add(cur.toString().trim());
                    }
                    cur.setLength(0);
                }
            }
            cur.append('\n');
        }
        if (!cur.toString().isBlank()) {
            out.add(cur.toString().trim());
        }
        return out;
    }
}
