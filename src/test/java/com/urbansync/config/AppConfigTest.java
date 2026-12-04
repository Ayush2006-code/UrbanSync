package com.urbansync.config;

import com.urbansync.exception.ConfigurationException;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppConfigTest {

    static Map<String, String> base() {
        Map<String, String> env = new HashMap<>();
        env.put("URBANSYNC_DB_URL", "jdbc:mysql://localhost:3306/urbansync");
        env.put("URBANSYNC_DB_USER", "urbansync_app");
        env.put("URBANSYNC_DB_PASSWORD", "s3cret-value");
        return env;
    }

    @Test
    void missingSettingsAreNamedWithoutValues() {
        ConfigurationException e = assertThrows(ConfigurationException.class, () -> AppConfig.load(k -> null, k -> null));
        assertTrue(e.getMessage().contains("URBANSYNC_DB_URL"));
        assertTrue(e.getMessage().contains("URBANSYNC_DB_PASSWORD"));
    }

    @Test
    void developmentDefaults() {
        AppConfig c = AppConfig.load(base()::get, k -> null);
        assertFalse(c.isProduction());
        assertFalse(c.secureCookies());
        assertEquals(10, c.dbPoolSize());
        assertFalse(c.describe().contains("s3cret-value"), "password never logged");
    }

    @Test
    void productionTurnsOnSecureCookies() {
        Map<String, String> env = base();
        env.put("URBANSYNC_ENV", "production");
        env.put("URBANSYNC_BASE_URL", "https://city.example.org/urbansync/");
        AppConfig c = AppConfig.load(env::get, k -> null);
        assertTrue(c.isProduction());
        assertTrue(c.secureCookies());
        assertEquals("https://city.example.org/urbansync", c.baseUrl());
    }

    @Test
    void systemPropertiesOverrideEnvironment() {
        AppConfig c = AppConfig.load(base()::get, k -> k.equals("urbansync.db.pool.size") ? "4" : null);
        assertEquals(4, c.dbPoolSize());
    }

    @Test
    void invalidValuesAreRejectedClearly() {
        Map<String, String> env = base();
        env.put("URBANSYNC_DB_URL", "jdbc:postgresql://x/y");
        assertThrows(ConfigurationException.class, () -> AppConfig.load(env::get, k -> null));
        Map<String, String> env2 = base();
        env2.put("URBANSYNC_DB_POOL_SIZE", "500");
        assertThrows(ConfigurationException.class, () -> AppConfig.load(env2::get, k -> null));
        Map<String, String> env3 = base();
        env3.put("URBANSYNC_ENV", "staging");
        assertThrows(ConfigurationException.class, () -> AppConfig.load(env3::get, k -> null));
    }

    @Test
    void urlPasswordIsMaskedInDescription() {
        Map<String, String> env = base();
        env.put("URBANSYNC_DB_URL", "jdbc:mysql://h/db?user=x&password=leak");
        assertFalse(AppConfig.load(env::get, k -> null).describe().contains("leak"));
    }
}
