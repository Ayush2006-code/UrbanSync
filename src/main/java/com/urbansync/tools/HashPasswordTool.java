package com.urbansync.tools;

import com.urbansync.security.PasswordHasher;
import com.urbansync.security.PasswordPolicy;
import com.urbansync.util.Validator;

import java.io.Console;
import java.util.Map;

/**
 * Command-line helper that prints a BCrypt hash for a password, used to create the first
 * real administrator account without ever storing a plain-text password in SQL.
 *
 * <p>After {@code mvn package}, run it with the exploded WAR folder on the class path
 * (exact Windows command in database/README.md): classes from
 * {@code target/urbansync/WEB-INF/classes} and jars from {@code target/urbansync/WEB-INF/lib}.</p>
 * The password is read without echo when a console is available.
 */
public final class HashPasswordTool {

    private HashPasswordTool() {
    }

    public static void main(String[] args) {
        String password;
        Console console = System.console();
        if (console != null) {
            char[] first = console.readPassword("New password: ");
            char[] second = console.readPassword("Repeat password: ");
            if (first == null || second == null || !new String(first).equals(new String(second))) {
                System.err.println("Passwords do not match.");
                System.exit(1);
                return;
            }
            password = new String(first);
        } else if (args.length == 1) {
            password = args[0]; // non-interactive use (e.g. IDE run configuration)
        } else {
            System.err.println("Run this tool from a terminal, or pass the password as the only argument.");
            System.exit(1);
            return;
        }
        Validator v = new Validator();
        PasswordPolicy.check(password, "password", v);
        if (v.hasErrors()) {
            Map<String, String> errors = v.errors();
            System.err.println("Password rejected: " + errors.get("password"));
            System.exit(1);
            return;
        }
        System.out.println(new PasswordHasher().hash(password));
    }
}
