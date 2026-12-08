package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;

import java.util.Locale;

public class Account {
    public static final int MAX_EMAIL_LENGTH = 254;

    private final Long id;
    private final String email;
    private final String passwordHash;

    public Account(Long id, String email, String passwordHash) {
        this.id = id;
        this.email = normalizeEmail(email);
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new DomainValidationException("password", "An encoded password is required");
        }
        this.passwordHash = passwordHash;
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

    public String getPasswordHash() {
        return passwordHash;
    }
}
