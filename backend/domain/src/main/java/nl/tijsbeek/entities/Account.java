package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.regex.Pattern;

public class Account {
    public static final int MAX_EMAIL_LENGTH = 254;

    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z0-9-]{3,32}");

    private final String name;
    private final Long id;
    private final String email;
    private final String passwordHash;

    public Account(Long id, String name, String email, String passwordHash) {
        this.id = id;
        this.name = validateName(name);
        this.email = normalizeEmail(email);
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new DomainValidationException("password", "An encoded password is required");
        }
        this.passwordHash = passwordHash;
    }

    private Account(Long id, String name, String email) {
        this.id = id;
        this.name = validateName(name);
        this.email = normalizeEmail(email);
        this.passwordHash = null;
    }

    public static Account withoutPassword(Long id, String name, String email) {
        return new Account(id, name, email);
    }

    /** Returns whether the handle contains 3–32 ASCII letters, digits, or hyphens. */
    public static boolean isValidName(@Nullable String name) {
        return name != null && NAME_PATTERN.matcher(name).matches();
    }

    /**
     * Returns the handle as supplied, preserving letter case.
     *
     * @throws DomainValidationException if the handle is invalid
     */
    public static String validateName(@Nullable String name) {
        if (!isValidName(name)) {
            throw new DomainValidationException("name", "Handle must be 3–32 ASCII letters, digits, or hyphens");
        }
        return name;
    }

    public String getName() {
        return name;
    }

    public static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new DomainValidationException("email", "Email is required");
        }
        String normalized = email.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_EMAIL_LENGTH) {
            throw new DomainValidationException("email",
                    "Email cannot exceed " + MAX_EMAIL_LENGTH + " characters");
        }
        return normalized;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public @Nullable String getPasswordHash() {
        return passwordHash;
    }
}
