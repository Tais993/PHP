package nl.tijsbeek.integration.repository;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;
import nl.tijsbeek.exceptions.DuplicateAccountNameException;
import nl.tijsbeek.integration.fixtures.IntegrationTestBase;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
import nl.tijsbeek.interfaces.services.PasswordHasher;
import nl.tijsbeek.testing.annotations.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestConstructor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class AccountRepositoryIntegrationTest extends IntegrationTestBase {
    private static final String ENCODED_PASSWORD = "encoded-password-fixture";

    private final AccountRepository accountRepository;
    private final PasswordHasher passwordHasher;
    private final JdbcTemplate jdbcTemplate;

    AccountRepositoryIntegrationTest(JdbcTemplate jdbcTemplate, AccountRepository accountRepository,
                                     PasswordHasher passwordHasher) {
        super(jdbcTemplate);
        this.accountRepository = accountRepository;
        this.passwordHasher = passwordHasher;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void findsAndUpdatesHandlesAndRejectsConflicts() {
        Account original = accountRepository.save(Account.withoutPassword(null, "ada", "ada@example.com"));
        Account other = accountRepository.save(Account.withoutPassword(null, "other", "other@example.com"));

        long otherId = other.getId();
        assertThat(accountRepository.findByName("ADA").orElseThrow().getId()).isEqualTo(original.getId());
        assertThatThrownBy(() -> accountRepository.updateName(otherId, "ada"))
                .isInstanceOf(DuplicateAccountNameException.class);
        assertThat(accountRepository.findById(other.getId()).orElseThrow().getName()).isEqualTo("other");
        assertThat(accountRepository.updateName(other.getId(), "new-name").orElseThrow().getName())
                .isEqualTo("new-name");
    }

    @Test
    void savesNormalizedEmailAndEncodedPasswordAndFindsAccountByEmail() {
        Account saved = accountRepository.save(new Account(null, "ada", " Ada@Example.COM ", ENCODED_PASSWORD));

        assertThat(saved.getId()).isPositive();
        assertThat(jdbcTemplate.queryForMap(
                "SELECT email, password_hash FROM account WHERE id = ?", saved.getId()))
                .containsEntry("email", "ada@example.com")
                .containsEntry("password_hash", ENCODED_PASSWORD);
        assertThat(accountRepository.findByEmail(" ADA@example.com ")).hasValueSatisfying(account -> {
            assertThat(account.getId()).isEqualTo(saved.getId());
            assertThat(account.getEmail()).isEqualTo("ada@example.com");
            assertThat(account.getPasswordHash()).isEqualTo(ENCODED_PASSWORD);
        });
        assertThat(accountRepository.findByEmail("missing@example.com")).isEmpty();
    }

    @Test
    void findsAccountOnlyWhenCredentialsMatch() {
        String password = "test password";
        Account saved = accountRepository.save(new Account(null, "ada", "ada@example.com", passwordHasher.encode(password)));

        assertThat(accountRepository.findByCredentials(" ADA@example.com ", password))
                .hasValueSatisfying(account -> assertThat(account.getId()).isEqualTo(saved.getId()));
        assertThat(accountRepository.findByCredentials("ada@example.com", "wrong password")).isEmpty();
        assertThat(accountRepository.findByCredentials("missing@example.com", password)).isEmpty();
    }

    @Test
    void readsPasswordlessAccountAndRejectsPasswordLogin() {
        Account saved = accountRepository.save(Account.withoutPassword(null, "ada", " Ada@Example.COM "));

        assertThat(accountRepository.findByEmail(" ADA@example.com ")).hasValueSatisfying(account -> {
            assertThat(account.getId()).isEqualTo(saved.getId());
            assertThat(account.getEmail()).isEqualTo("ada@example.com");
            assertThat(account.getPasswordHash()).isNull();
        });
        assertThat(accountRepository.findByCredentials("ada@example.com", "missing-account")).isEmpty();
    }

    @Test
    void rejectsDuplicateNormalizedEmailAndPreservesOriginalAccount() {
        Account original = accountRepository.save(new Account(null, "ada", "ada@example.com", ENCODED_PASSWORD));

        Account passwordAccount = new Account(null, "other", " ADA@EXAMPLE.COM ", "another-encoded-password");
        Account passwordlessAccount = Account.withoutPassword(null, "ada", " ADA@example.com ");

        assertThatThrownBy(() -> accountRepository.save(passwordAccount))
                .isInstanceOf(DuplicateAccountEmailException.class);
        assertThatThrownBy(() -> accountRepository.save(passwordlessAccount))
                .isInstanceOf(DuplicateAccountEmailException.class);
        assertThat(accountRepository.findByEmail("ada@example.com")).hasValueSatisfying(account -> {
            assertThat(account.getId()).isEqualTo(original.getId());
            assertThat(account.getPasswordHash()).isEqualTo(ENCODED_PASSWORD);
        });
    }

    @Test
    void passwordlessAccountReservesItsNormalizedEmail() {
        accountRepository.save(Account.withoutPassword(null, "ada", " Ada@Example.COM "));

        Account duplicate = new Account(null, "other", "ada@example.com", ENCODED_PASSWORD);

        assertThatThrownBy(() -> accountRepository.save(duplicate))
                .isInstanceOf(DuplicateAccountEmailException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ada@Example.COM", "\tada@example.com", "ada@example.com ", ""})
    void databaseRejectsNonNormalizedEmail(String email) {
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO account (name, email, password_hash) VALUES ('ada', ?, ?)", email, ENCODED_PASSWORD))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("account_email_normalized");
    }
}
