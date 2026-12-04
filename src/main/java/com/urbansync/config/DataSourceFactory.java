package com.urbansync.config;

import com.urbansync.exception.ConfigurationException;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Creates the HikariCP connection pool and checks that the schema is installed. */
public final class DataSourceFactory {

    private DataSourceFactory() {
    }

    public static HikariDataSource create(AppConfig config) {
        HikariConfig hc = new HikariConfig();
        hc.setPoolName("urbansync-pool");
        // Explicit driver class: inside Tomcat, DriverManager cannot always see drivers in WEB-INF/lib.
        hc.setDriverClassName("com.mysql.cj.jdbc.Driver");
        hc.setJdbcUrl(config.dbUrl());
        hc.setUsername(config.dbUser());
        hc.setPassword(config.dbPassword());
        hc.setMaximumPoolSize(config.dbPoolSize());
        hc.setMinimumIdle(Math.min(2, config.dbPoolSize()));
        hc.setConnectionTimeout(10_000);
        hc.setMaxLifetime(25 * 60_000L);   // below MySQL's default wait_timeout
        hc.setInitializationFailTimeout(1); // fail fast at startup with a clear message
        hc.addDataSourceProperty("cachePrepStmts", "true");
        hc.addDataSourceProperty("prepStmtCacheSize", "250");
        hc.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        hc.addDataSourceProperty("useServerPrepStmts", "true");
        try {
            return new HikariDataSource(hc);
        } catch (RuntimeException e) {
            throw new ConfigurationException("Cannot connect to the database at " + safeUrl(config)
                    + ". Check that MySQL is running and that URBANSYNC_DB_URL, URBANSYNC_DB_USER and "
                    + "URBANSYNC_DB_PASSWORD are correct. Cause: " + rootMessage(e), e);
        }
    }

    /** Verifies that the UrbanSync tables exist (i.e. database/init_all.sql has been run). */
    public static void verifySchema(DataSource dataSource) {
        try (Connection c = dataSource.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM scenario_definitions")) {
            rs.next();
        } catch (SQLException e) {
            throw new ConfigurationException("Connected to MySQL, but the UrbanSync tables were not found. "
                    + "Run database/init_all.sql (see database/README.md). Cause: " + e.getMessage(), e);
        }
    }

    private static String safeUrl(AppConfig config) {
        return config.dbUrl().replaceAll("(?i)(password=)[^&]*", "$1****");
    }

    private static String rootMessage(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage();
        return message == null ? root.getClass().getSimpleName() : message;
    }
}
