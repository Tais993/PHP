package nl.tijsbeek.repositories.domain;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.AccountOwnsBoardsException;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
import nl.tijsbeek.interfaces.services.PasswordHasher;
import nl.tijsbeek.mapper.AccountMapper;
import nl.tijsbeek.repositories.jpa.AccountJpaRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public class AccountRepositoryImpl implements AccountRepository {
    private static final String UNIQUE_EMAIL_CONSTRAINT = "account_email_unique";
    private static final String BOARD_OWNER_CONSTRAINT = "board_access_account_id_fkey";

    private final AccountJpaRepository jpaRepository;

    private final PasswordHasher passwordHasher;
    private final String missingAccountHash;

    public AccountRepositoryImpl(AccountJpaRepository jpaRepository, PasswordHasher passwordHasher) {
        this.jpaRepository = jpaRepository;
        this.passwordHasher = passwordHasher;
        this.missingAccountHash = passwordHasher.encode("missing-account");
    }

    @Override
    public boolean existsById(long id) {
        return jpaRepository.existsById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Account> findById(long id) {
        return jpaRepository.findById(id).map(AccountMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Account> findByEmail(String email) {
        return lookupByEmail(email);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Account> findByCredentials(String email, String password) {
        Optional<Account> account = lookupByEmail(email)
                .filter(candidate -> candidate.getPasswordHash() != null);

        String passwordHash = account.map(Account::getPasswordHash).orElse(missingAccountHash);
        return passwordHasher.matches(password, passwordHash) ? account : Optional.empty();
    }

    private Optional<Account> lookupByEmail(String email) {
        return jpaRepository.findByEmail(Account.normalizeEmail(email))
                .map(AccountMapper::toDomain);
    }

    @Override
    @Transactional
    public Account save(Account account) {
        try {
            return AccountMapper.toDomain(jpaRepository.saveAndFlush(AccountMapper.toJpa(account)));
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && UNIQUE_EMAIL_CONSTRAINT.equals(violation.getConstraintName())) {
                throw new DuplicateAccountEmailException(exception);
            }
            throw exception;
        }
    }

    @Override
    @Transactional
    public Optional<Account> updateEmail(long id, String email) {
        return jpaRepository.findById(id).map(entity -> {
            entity.setEmail(email);
            try {
                jpaRepository.flush();
            } catch (DataIntegrityViolationException exception) {
                if (exception.getCause() instanceof ConstraintViolationException violation
                        && UNIQUE_EMAIL_CONSTRAINT.equals(violation.getConstraintName())) {
                    throw new DuplicateAccountEmailException(exception);
                }
                throw exception;
            }
            return AccountMapper.toDomain(entity);
        });
    }

    @Override
    @Transactional
    public void deleteById(long id) {
        try {
            jpaRepository.removeNonOwnerMemberships(id);
            jpaRepository.deleteById(id);
            jpaRepository.flush();

        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && BOARD_OWNER_CONSTRAINT.equals(violation.getConstraintName())) {
                throw new AccountOwnsBoardsException(exception);
            }
            throw exception;
        }
    }
}
