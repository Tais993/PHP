package nl.tijsbeek.integration.repository;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.entities.ExternalIdentity;
import nl.tijsbeek.exceptions.ExternalIdentityConflictException;
import nl.tijsbeek.integration.fixtures.IntegrationTestBase;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
import nl.tijsbeek.interfaces.repositories.ExternalIdentityRepository;
import nl.tijsbeek.testing.annotations.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestConstructor;

import static nl.tijsbeek.entities.ExternalIdentityProvider.GITHUB;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class ExternalIdentityRepositoryIntegrationTest extends IntegrationTestBase {
    private final AccountRepository accountRepository;
    private final ExternalIdentityRepository identityRepository;

    ExternalIdentityRepositoryIntegrationTest(JdbcTemplate jdbcTemplate, AccountRepository accountRepository,
                                              ExternalIdentityRepository identityRepository) {
        super(jdbcTemplate);
        this.accountRepository = accountRepository;
        this.identityRepository = identityRepository;
    }

    @Test
    void findsIdentityByProviderAndSubject() {
        Account account = accountRepository.save(Account.withoutPassword(null, "ada", "ada@example.com"));
        ExternalIdentity identity = new ExternalIdentity(account.getId(), GITHUB, "12345");

        identityRepository.add(identity);

        assertThat(identityRepository.find(GITHUB, "12345")).contains(identity);
        assertThat(identityRepository.find(GITHUB, "54321")).isEmpty();
    }

    @Test
    void rejectsDuplicateProviderSubjectAndPreservesOriginalAccount() {
        ExternalIdentity original = new ExternalIdentity(ownerAccountId(), GITHUB, "12345");
        Account other = accountRepository.save(Account.withoutPassword(null, "ada", "ada@example.com"));
        identityRepository.add(original);

        assertThatThrownBy(() -> identityRepository.add(new ExternalIdentity(other.getId(), GITHUB, "12345")))
                .isInstanceOf(ExternalIdentityConflictException.class);
        assertThat(identityRepository.find(GITHUB, "12345")).contains(original);
    }

    @Test
    void removesIdentityWhenAccountIsDeleted() {
        Account account = accountRepository.save(Account.withoutPassword(null, "ada", "ada@example.com"));
        identityRepository.add(new ExternalIdentity(account.getId(), GITHUB, "12345"));

        accountRepository.deleteById(account.getId());

        assertThat(identityRepository.find(GITHUB, "12345")).isEmpty();
    }
}
