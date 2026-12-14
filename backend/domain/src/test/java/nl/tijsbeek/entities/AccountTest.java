package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountTest {
    private static final String ENCODED_PASSWORD = "encoded-password-fixture";

    @Test
    void normalizesEmailAndPreservesAccountIdAndEncodedPassword() {
        Account account = new Account(7L, "\t Ada@Example.COM  ", ENCODED_PASSWORD);

        assertEquals(7L, account.getId());
        assertEquals("ada@example.com", account.getEmail());
        assertEquals(ENCODED_PASSWORD, account.getPasswordHash());
    }

    @Test
    void createsPasswordlessAccountWithNormalizedEmail() {
        Account account = Account.withoutPassword(7L, " Ada@Example.COM ");

        assertEquals(7L, account.getId());
        assertEquals("ada@example.com", account.getEmail());
        assertNull(account.getPasswordHash());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " \t")
    void rejectsMissingEmail(String email) {
        assertEquals("email", assertThrows(DomainValidationException.class,
                () -> new Account(null, email, ENCODED_PASSWORD)).getField());
    }

    @Test
    void checksEmailLengthAfterNormalization() {
        String email = "a".repeat(Account.MAX_EMAIL_LENGTH - "@example.com".length()) + "@example.com";

        assertEquals(email, new Account(null, " " + email + " ", ENCODED_PASSWORD).getEmail());
        assertEquals("email", assertThrows(DomainValidationException.class,
                () -> new Account(null, "a" + email, ENCODED_PASSWORD)).getField());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " \t")
    void rejectsMissingEncodedPassword(String encodedPassword) {
        assertEquals("password", assertThrows(DomainValidationException.class,
                () -> new Account(null, "ada@example.com", encodedPassword)).getField());
    }
}
