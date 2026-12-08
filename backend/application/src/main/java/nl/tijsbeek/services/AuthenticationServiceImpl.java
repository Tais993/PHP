package nl.tijsbeek.services;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.DomainValidationException;
import nl.tijsbeek.exceptions.InvalidCredentialsException;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
import nl.tijsbeek.interfaces.services.AccountService;
import nl.tijsbeek.interfaces.services.AuthenticationService;
import nl.tijsbeek.interfaces.services.PasswordHasher;
import nl.tijsbeek.interfaces.services.TokenIssuer;
import nl.tijsbeek.results.AuthenticationResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthenticationServiceImpl implements AuthenticationService {
    private static final int MIN_REGISTRATION_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 1024;

    private final AccountService accountService;
    private final AccountRepository accountRepository;
    private final PasswordHasher passwordHasher;
    private final TokenIssuer tokenIssuer;
    private final String missingAccountHash;

    public AuthenticationServiceImpl(AccountService accountService, AccountRepository accountRepository,
                                     PasswordHasher passwordHasher, TokenIssuer tokenIssuer) {
        this.accountService = accountService;
        this.accountRepository = accountRepository;
        this.passwordHasher = passwordHasher;
        this.tokenIssuer = tokenIssuer;
        this.missingAccountHash = passwordHasher.encode("missing-account");
    }

    @Override
    @Transactional
    public AuthenticationResult register(String email, String password) {
        requireValidPassword(password);

        if (password.length() < MIN_REGISTRATION_PASSWORD_LENGTH) {
            throw new DomainValidationException("password",
                    "Password must be at least " + MIN_REGISTRATION_PASSWORD_LENGTH + " characters");
        }

        tokenIssuer.requireAvailable();
        Account account = accountService.createAccount(email, passwordHasher.encode(password));
        return new AuthenticationResult(account, tokenIssuer.issue(account.getId()));
    }

    @Override
    public AuthenticationResult login(String email, String password) {
        requireValidPassword(password);

        tokenIssuer.requireAvailable();
        Account account = accountRepository.findByEmail(email).orElse(null);
        // Perform the same password hashing work for an unknown email.
        String passwordHash = account == null ? missingAccountHash : account.getPasswordHash();
        boolean passwordMatches = passwordHasher.matches(password, passwordHash);

        if (account == null || !passwordMatches) {
            throw new InvalidCredentialsException();
        }

        return new AuthenticationResult(account, tokenIssuer.issue(account.getId()));
    }

    private static void requireValidPassword(String password) {
        if (password == null || password.isBlank()) {
            throw new DomainValidationException("password", "Password is required");
        }
        if (password.length() > MAX_PASSWORD_LENGTH) {
            throw new DomainValidationException("password",
                    "Password cannot exceed " + MAX_PASSWORD_LENGTH + " characters");
        }
    }
}
