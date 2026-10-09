package com.urbansync.security;

import org.bouncycastle.crypto.generators.OpenBSDBCrypt;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/**
 * BCrypt password hashing using the maintained Bouncy Castle implementation
 * ({@code OpenBSDBCrypt}). Produces standard {@code $2y$} hashes with a random
 * 16-byte salt; the work factor defaults to 12.
 */
public final class PasswordHasher {

    public static final int DEFAULT_COST = 12;
    /** BCrypt only uses the first 72 bytes of a password; longer ones are rejected by policy. */
    public static final int MAX_PASSWORD_BYTES = 72;

    private final int cost;
    private final SecureRandom random = new SecureRandom();
    /** Used to spend equal time when an account does not exist (prevents user enumeration by timing). */
    private final String dummyHash;

    public PasswordHasher() {
        this(DEFAULT_COST);
    }

    public PasswordHasher(int cost) {
        if (cost < 4 || cost > 31) {
            throw new IllegalArgumentException("BCrypt cost must be between 4 and 31");
        }
        this.cost = cost;
        this.dummyHash = hash("not-a-real-password-" + random.nextLong());
    }

    public String hash(String password) {
        requireUsable(password);
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        return OpenBSDBCrypt.generate("2y", password.toCharArray(), salt, cost);
    }

    /** Returns true when the password matches; false for a mismatch or a malformed hash. */
    public boolean verify(String password, String hash) {
        if (password == null || hash == null || password.isEmpty()) {
            return false;
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            return false;
        }
        try {
            return OpenBSDBCrypt.checkPassword(hash, password.toCharArray());
        } catch (RuntimeException e) {
            // Bouncy Castle signals malformed hashes with IllegalArgumentException or DataLengthException.
            return false;
        }
    }

    /** Performs a verification against a throw-away hash so failed logins take similar time. */
    public void burnTime(String password) {
        verify(password == null || password.isEmpty() ? "x" : password, dummyHash);
    }

    private static void requireUsable(String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Password must not be empty");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new IllegalArgumentException("Password exceeds " + MAX_PASSWORD_BYTES + " bytes");
        }
    }
}
