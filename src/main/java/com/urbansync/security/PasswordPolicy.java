package com.urbansync.security;

import com.urbansync.util.Validator;

import java.nio.charset.StandardCharsets;

/** Password strength rules applied whenever a password is set or changed. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 10;

    private PasswordPolicy() {
    }

    /** Adds an error to {@code validator} for {@code field} if the password is too weak. */
    public static void check(String password, String field, Validator validator) {
        if (password == null) {
            return; // "required" is reported by the input reader
        }
        if (password.length() < MIN_LENGTH) {
            validator.add(field, "Password must be at least " + MIN_LENGTH + " characters.");
        } else if (password.getBytes(StandardCharsets.UTF_8).length > PasswordHasher.MAX_PASSWORD_BYTES) {
            validator.add(field, "Password must be at most 72 bytes.");
        } else if (!password.chars().anyMatch(Character::isUpperCase)
                || !password.chars().anyMatch(Character::isLowerCase)
                || !password.chars().anyMatch(Character::isDigit)) {
            validator.add(field, "Password must contain upper-case, lower-case letters and a digit.");
        } else if (password.isBlank() || !password.strip().equals(password)) {
            validator.add(field, "Password must not start or end with spaces.");
        }
    }
}
