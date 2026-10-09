package com.urbansync.security;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityTokensTest {

    @Test
    void tokensAreUrlSafeAndUnique() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            String t = SecurityTokens.newToken();
            assertTrue(t.matches("[A-Za-z0-9_-]{43}"), "256-bit base64url token: " + t);
            assertTrue(seen.add(t));
        }
    }

    @Test
    void sha256MatchesKnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", SecurityTokens.sha256Hex("abc"));
    }

    @Test
    void constantTimeEqualsComparesValues() {
        assertTrue(SecurityTokens.constantTimeEquals("token-1", "token-1"));
        assertFalse(SecurityTokens.constantTimeEquals("token-1", "token-2"));
        assertFalse(SecurityTokens.constantTimeEquals("token-1", null));
        assertFalse(SecurityTokens.constantTimeEquals(null, null));
    }
}
