package com.urbansync.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher(4); // low cost keeps the test fast

    @Test
    void hashIsBcryptAndVerifiesTheOriginalPassword() {
        String hash = hasher.hash("Correct#Horse9");
        assertTrue(hash.startsWith("$2y$04$"), "BCrypt format with the configured cost");
        assertTrue(hasher.verify("Correct#Horse9", hash));
    }

    @Test
    void wrongPasswordDoesNotVerify() {
        String hash = hasher.hash("Correct#Horse9");
        assertFalse(hasher.verify("correct#horse9", hash));
        assertFalse(hasher.verify("", hash));
        assertFalse(hasher.verify(null, hash));
    }

    @Test
    void samePasswordGetsDifferentSaltedHashes() {
        assertNotEquals(hasher.hash("Repeat#Pass1"), hasher.hash("Repeat#Pass1"));
    }

    @Test
    void plaintextOrMalformedHashNeverVerifies() {
        assertFalse(hasher.verify("Secret#Pass1", "Secret#Pass1"));
        assertFalse(hasher.verify("Secret#Pass1", "$2y$04$tooShort"));
        assertFalse(hasher.verify("Secret#Pass1", null));
    }

    @Test
    void passwordsLongerThan72BytesAreRejected() {
        String tooLong = "A1a".repeat(30);
        assertThrows(IllegalArgumentException.class, () -> hasher.hash(tooLong));
        assertFalse(hasher.verify(tooLong, hasher.hash("Short#Pass1")));
    }

    @Test
    void demoSeedHashMatchesTheDocumentedDemoPassword() throws Exception {
        String sql = new String(java.nio.file.Files.readAllBytes(java.nio.file.Path.of("database/04_demo_users.sql")));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("'(\\$2y\\$12\\$[./A-Za-z0-9]{53})'").matcher(sql);
        assertTrue(m.find(), "04_demo_users.sql contains a BCrypt hash");
        assertTrue(hasher.verify("UrbanSync#Demo2026", m.group(1)));
    }
}
