package nl.tijsbeek.services;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.DomainValidationException;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {
    private static final String ENCODED_PASSWORD = "encoded-password-fixture";

    @Mock
    private AccountRepository accountRepository;

    @Test
    void createsNormalizedAccountAndReturnsThePersistedIdentity() {
        Account persisted = new Account(7L, "ada@example.com", ENCODED_PASSWORD);
        when(accountRepository.save(any(Account.class))).thenReturn(persisted);

        Account result = new AccountServiceImpl(accountRepository)
                .createAccount(" Ada@Example.COM ", ENCODED_PASSWORD);

        ArgumentCaptor<Account> account = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(account.capture());
        assertNull(account.getValue().getId());
        assertEquals("ada@example.com", account.getValue().getEmail());
        assertEquals(ENCODED_PASSWORD, account.getValue().getPasswordHash());
        assertSame(persisted, result);
    }

    @Test
    void rejectsInvalidAccountBeforePersistence() {
        AccountServiceImpl service = new AccountServiceImpl(accountRepository);

        assertThrows(DomainValidationException.class, () -> service.createAccount(" ", ENCODED_PASSWORD));
        verifyNoInteractions(accountRepository);
    }
}
