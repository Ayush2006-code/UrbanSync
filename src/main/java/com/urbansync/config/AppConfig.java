package com.urbansync.config;

import com.urbansync.exception.ConfigurationException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Function;

/**
 * Immutable application configuration.
 *
 * <p>Each setting is looked up, in order of precedence, as</p>
 * <ol>
 *   <li>a JVM system property, e.g. {@code -Durbansync.db.url=...}</li>
 *   <li>an environment variable, e.g. {@code URBANSYNC_DB_URL}</li>
 *   <li>a properties file named by {@code URBANSYNC_CONFIG_FILE} (keys in either style)</li>
 * </ol>
 *
 * <p>Secrets are never written to logs; {@link #describe()} masks the password.</p>
 */
public final class AppConfig {

    public enum Environment { DEVELOPMENT, PRODUCTION }

    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;
    private final Environment environment;
    private final boolean secureCookies;
    private final int dbPoolSize;
    private final int simulationThreads;
    private final String baseUrl;

    private AppConfig(String dbUrl, String dbUser, String dbPassword, Environment environment,
                      boolean secureCookies, int dbPoolSize, int simulationThreads, String baseUrl) {
        this.dbUrl = dbUrl;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
        this.environment = environment;
        this.secureCookies = secureCookies;
        this.dbPoolSize = dbPoolSize;
        this.simulationThreads = simulationThreads;
        this.baseUrl = baseUrl;
    }

    /** Loads configuration from the real JVM properties and process environment. */
    public static AppConfig load() {
        return load(System::getenv, System::getProperty);
    }

    /** Testable variant: {@code env} and {@code sysProps} are lookup functions returning null when unset. */
    public static AppConfig load(Function<String, String> env, Function<String, String> sysProps) {
        Properties file = loadFile(firstNonBlank(sysProps.apply("urbansync.config.file"),
                env.apply("URBANSYNC_CONFIG_FILE")));
        Function<String, String> lookup = name -> {
            String propertyName = name.toLowerCase(Locale.ROOT).replace('_', '.');
            return firstNonBlank(sysProps.apply(propertyName), env.apply(name),
                    file.getProperty(name), file.getProperty(propertyName));
        };

        List<String> missing = new ArrayList<>();
        String url = lookup.apply("URBANSYNC_DB_URL");
        String user = lookup.apply("URBANSYNC_DB_USER");
        String password = lookup.apply("URBANSYNC_DB_PASSWORD");
        if (url == null) {
            missing.add("URBANSYNC_DB_URL");
        }
        if (user == null) {
            missing.add("URBANSYNC_DB_USER");
        }
        if (password == null) {
            missing.add("URBANSYNC_DB_PASSWORD");
        }
        if (!missing.isEmpty()) {
            throw new ConfigurationException("Missing required configuration: " + String.join(", ", missing)
                    + ". Set them as environment variables for Tomcat (see docs/deployment.md, "
                    + "\"Configuring Tomcat\") or in the file named by URBANSYNC_CONFIG_FILE.");
        }
        if (!url.startsWith("jdbc:mysql://")) {
            throw new ConfigurationException("URBANSYNC_DB_URL must start with jdbc:mysql:// "
                    + "(example: jdbc:mysql://localhost:3306/urbansync).");
        }

        String envName = lookup.apply("URBANSYNC_ENV");
        Environment environment;
        try {
            environment = envName == null ? Environment.DEVELOPMENT
                    : Environment.valueOf(envName.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ConfigurationException("URBANSYNC_ENV must be 'development' or 'production'.");
        }

        String secure = lookup.apply("URBANSYNC_SECURE_COOKIES");
        boolean secureCookies = secure == null ? environment == Environment.PRODUCTION
                : Boolean.parseBoolean(secure.trim());

        int pool = intSetting(lookup, "URBANSYNC_DB_POOL_SIZE", 10, 2, 50);
        int threads = intSetting(lookup, "URBANSYNC_SIM_THREADS",
                Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors())), 1, 16);

        String baseUrl = lookup.apply("URBANSYNC_BASE_URL");
        if (baseUrl != null) {
            if (!baseUrl.matches("https?://[^\\s]+")) {
                throw new ConfigurationException("URBANSYNC_BASE_URL must be an http(s) URL.");
            }
            baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        }
        return new AppConfig(url.trim(), user.trim(), password, environment, secureCookies, pool, threads, baseUrl);
    }

    private static int intSetting(Function<String, String> lookup, String name, int def, int min, int max) {
        String raw = lookup.apply(name);
        if (raw == null) {
            return def;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < min || value > max) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException e) {
            throw new ConfigurationException(name + " must be a whole number between " + min + " and " + max + ".");
        }
    }

    private static Properties loadFile(String path) {
        Properties properties = new Properties();
        if (path == null) {
            return properties;
        }
        Path file = Path.of(path);
        if (!Files.isRegularFile(file)) {
            throw new ConfigurationException("URBANSYNC_CONFIG_FILE points to a file that does not exist: " + path);
        }
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
            return properties;
        } catch (IOException e) {
            throw new ConfigurationException("Cannot read URBANSYNC_CONFIG_FILE: " + e.getMessage(), e);
        }
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    public String dbUrl() {
        return dbUrl;
    }

    public String dbUser() {
        return dbUser;
    }

    public String dbPassword() {
        return dbPassword;
    }

    public Environment environment() {
        return environment;
    }

    public boolean isProduction() {
        return environment == Environment.PRODUCTION;
    }

    public boolean secureCookies() {
        return secureCookies;
    }

    public int dbPoolSize() {
        return dbPoolSize;
    }

    public int simulationThreads() {
        return simulationThreads;
    }

    /** Public base URL (for links in reset messages); may be null. */
    public String baseUrl() {
        return baseUrl;
    }

    /** Safe one-line summary for the startup log (no password). */
    public String describe() {
        String safeUrl = dbUrl.replaceAll("(?i)(password=)[^&]*", "$1****");
        return "environment=" + environment + ", db=" + safeUrl + ", dbUser=" + dbUser
                + ", pool=" + dbPoolSize + ", simulationThreads=" + simulationThreads
                + ", secureCookies=" + secureCookies;
    }
}
