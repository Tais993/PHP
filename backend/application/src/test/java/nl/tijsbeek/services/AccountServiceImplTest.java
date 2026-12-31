package nl.tijsbeek.services;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.DomainValidationException;
import nl.tijsbeek.inputs.FieldUpdate;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {
    private static final String ENCODED_PASSWORD = "encoded-password-fixture";

    @Mock
    private AccountRepository accountRepository;

    @Test
    void updatesAValidHandleAndRejectsAnInvalidHandleBeforePersistence() {
        Account renamed = new Account(7L, "New-Name", "ada@example.com", ENCODED_PASSWORD);
        when(accountRepository.updateName(7L, "New-Name")).thenReturn(Optional.of(renamed));
        var service = new AccountServiceImpl(accountRepository);

        assertEquals(renamed, service.updateName(7L, "New-Name"));
        assertThrows(DomainValidationException.class, () -> service.updateName(7L, "New_Name"));
        verify(accountRepository, never()).updateName(7L, "New_Name");
    }

    @Test
    void updatesBothProfileFieldsInOneRepositoryCall() {
        var updated = new Account(7L, "new-name", "new@example.com", ENCODED_PASSWORD);
        when(accountRepository.updateProfile(7L, "new@example.com", "new-name")).thenReturn(Optional.of(updated));

        var service = new AccountServiceImpl(accountRepository);
        assertSame(updated, service.updateProfile(7L,
                new FieldUpdate<>(true, " NEW@Example.COM "), new FieldUpdate<>(true, "new-name")));
        verify(accountRepository).updateProfile(7L, "new@example.com", "new-name");
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void rejectsAnInvalidProfileBeforeWritingEitherField() {
        AccountServiceImpl service = new AccountServiceImpl(accountRepository);
        FieldUpdate<String> email = new FieldUpdate<>(true, "new@example.com");
        FieldUpdate<String> invalidName = new FieldUpdate<>(true, "Invalid_Name");

        assertThrows(DomainValidationException.class, () -> service.updateProfile(7L, email, invalidName));
        verifyNoInteractions(accountRepository);
    }

    @Test
    void createsNormalizedAccountAndReturnsThePersistedIdentity() {
        Account persisted = new Account(7L, "ada", "ada@example.com", ENCODED_PASSWORD);
        when(accountRepository.save(any(Account.class))).thenReturn(persisted);

        Account result = new AccountServiceImpl(accountRepository)
                .createAccount("ada", " Ada@Example.COM ", ENCODED_PASSWORD);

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

        assertThrows(DomainValidationException.class, () -> service.createAccount("ada", " ", ENCODED_PASSWORD));
        verifyNoInteractions(accountRepository);
    }
}
