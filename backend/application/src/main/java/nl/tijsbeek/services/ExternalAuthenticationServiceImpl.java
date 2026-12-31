package nl.tijsbeek.services;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.entities.ExternalIdentity;
import nl.tijsbeek.entities.ExternalIdentityProvider;
import nl.tijsbeek.exceptions.AccountNotFoundException;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;
import nl.tijsbeek.exceptions.DuplicateAccountNameException;
import nl.tijsbeek.exceptions.ExternalIdentityConflictException;
import nl.tijsbeek.exceptions.VerifiedEmailRequiredException;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
import nl.tijsbeek.interfaces.repositories.ExternalIdentityRepository;
import nl.tijsbeek.interfaces.services.ExternalAuthenticationService;
import nl.tijsbeek.interfaces.services.TokenIssuer;
import nl.tijsbeek.results.AuthenticationResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;
import java.util.function.Supplier;

@Service
public class ExternalAuthenticationServiceImpl implements ExternalAuthenticationService {

    private final AccountRepository accounts;
    private final ExternalIdentityRepository identities;
    private final TokenIssuer tokenIssuer;
    private final TransactionTemplate transaction;

    public ExternalAuthenticationServiceImpl(AccountRepository accounts, ExternalIdentityRepository identities,
                                             TokenIssuer tokenIssuer, PlatformTransactionManager transactionManager) {
        this.accounts = accounts;
        this.identities = identities;
        this.tokenIssuer = tokenIssuer;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Override
    public long resolve(ExternalIdentityProvider provider, String subject, String login, Supplier<Optional<String>> verifiedEmail) {
        tokenIssuer.requireAvailable();
        Optional<ExternalIdentity> existing = identities.find(provider, subject);
        if (existing.isPresent()) {
            long accountId = existing.get().accountId();
            if (login != null && !login.equals(existing.get().login())
                    && identities.updateLogin(new ExternalIdentity(accountId, provider, subject, login)) == 0) {
                throw new ExternalIdentityConflictException(null);
            }
            return accountId;
        }

        String email = verifiedEmail.get().filter(address -> !address.isBlank())
                .map(Account::normalizeEmail)
                .orElseThrow(VerifiedEmailRequiredException::new);
        try {
            return resolveWithAvailableName(provider, subject, email, login);
        } catch (DuplicateAccountEmailException | ExternalIdentityConflictException exception) {
            // A concurrent sign-in may have committed the identity while this transaction was creating it.
            return identities.find(provider, subject).map(ExternalIdentity::accountId).orElseThrow(() -> exception);
        }
    }

    private long resolveWithAvailableName(ExternalIdentityProvider provider, String subject, String email, String login) {
        try {
            return resolveNewIdentity(provider, subject, email, login, login);
        } catch (DuplicateAccountNameException _) {
            // A registration or GitHub sign-in can claim the preferred handle concurrently.
            return resolveNewIdentity(provider, subject, email, login, null);
        }
    }

    private long resolveNewIdentity(ExternalIdentityProvider provider, String subject, String email, String login,
                                    String preferredName) {
        return transaction.execute(status -> identities.find(provider, subject)
                .map(ExternalIdentity::accountId)
                .orElseGet(() -> createAccount(provider, subject, email, login, preferredName)));
    }

    private long createAccount(ExternalIdentityProvider provider, String subject, String email, String login,
                               String preferredName) {
        if (accounts.findByEmail(email).isPresent()) {
            throw new DuplicateAccountEmailException();
        }

        Account account = Account.isValidName(preferredName) && accounts.findByName(preferredName).isEmpty()
                ? accounts.save(Account.withoutPassword(null, preferredName, email))
                : accounts.createPasswordlessWithGeneratedName(email);
        long accountId = account.getId();
        identities.add(new ExternalIdentity(accountId, provider, subject, login));

        return accountId;
    }

    @Override
    public Optional<ExternalIdentity> findIdentity(long accountId, ExternalIdentityProvider provider) {
        return identities.findByAccount(accountId, provider);
    }

    @Override
    @Transactional
    public void unlink(long accountId, ExternalIdentityProvider provider) {
        identities.deleteByAccount(accountId, provider);
    }

    @Override
    @Transactional
    public void link(long accountId, ExternalIdentityProvider provider, String subject, String login) {
        if (!accounts.existsById(accountId)) {
            throw new AccountNotFoundException();
        }
        ExternalIdentity identity = new ExternalIdentity(accountId, provider, subject, login);
        if (identities.updateLogin(identity) == 0) {
            identities.add(identity);
        }
    }

    @Override
    public Optional<AuthenticationResult> issueSession(long accountId) {
        return accounts.findById(accountId)
                .map(account -> new AuthenticationResult(account, tokenIssuer.issue(accountId)));
    }
}
