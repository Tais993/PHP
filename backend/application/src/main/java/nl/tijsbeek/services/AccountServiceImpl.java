package nl.tijsbeek.services;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.AccountNotFoundException;
import nl.tijsbeek.inputs.FieldUpdate;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
import nl.tijsbeek.interfaces.services.AccountService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;

    public AccountServiceImpl(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public Account createAccount(String name, String email, String encodedPassword) {
        return accountRepository.save(new Account(null, name, email, encodedPassword));
    }

    @Override
    public Account getAccount(long accountId) {
        return accountRepository.findById(accountId).orElseThrow(AccountNotFoundException::new);
    }

    @Override
    public Account updateEmail(long accountId, String email) {
        return accountRepository.updateEmail(accountId, Account.normalizeEmail(email))
                .orElseThrow(AccountNotFoundException::new);
    }

    @Override
    public Account updateName(long accountId, String name) {
        return accountRepository.updateName(accountId, Account.validateName(name))
                .orElseThrow(AccountNotFoundException::new);
    }

    @Override
    @Transactional
    public Account updateProfile(long accountId, FieldUpdate<String> email, FieldUpdate<String> name) {
        if (!email.supplied() && !name.supplied()) {
            return getAccount(accountId);
        }

        String normalizedEmail = email.supplied() ? Account.normalizeEmail(email.value()) : null;
        String validatedName = name.supplied() ? Account.validateName(name.value()) : null;
        return accountRepository.updateProfile(accountId, normalizedEmail, validatedName)
                .orElseThrow(AccountNotFoundException::new);
    }

    @Override
    public void deleteAccount(long accountId) {
        accountRepository.deleteById(accountId);
    }
}
