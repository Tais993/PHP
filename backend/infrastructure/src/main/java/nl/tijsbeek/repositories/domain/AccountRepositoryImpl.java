package nl.tijsbeek.repositories.domain;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.AccountOwnsBoardsException;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;
import nl.tijsbeek.exceptions.DuplicateAccountNameException;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
import nl.tijsbeek.interfaces.services.PasswordHasher;
import nl.tijsbeek.mapper.AccountMapper;
import nl.tijsbeek.repositories.jpa.AccountJpaRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.Optional;

@Repository
public class AccountRepositoryImpl implements AccountRepository {
    private static final String UNIQUE_NAME_CONSTRAINT = "account_name_unique";
    private static final String UNIQUE_EMAIL_CONSTRAINT = "account_email_unique";
    private static final String BOARD_OWNER_CONSTRAINT = "board_access_account_id_fkey";

    private final AccountJpaRepository jpaRepository;

    private final JdbcClient jdbc;
    private final PasswordHasher passwordHasher;
    private final String missingAccountHash;

    public AccountRepositoryImpl(AccountJpaRepository jpaRepository, PasswordHasher passwordHasher, DataSource dataSource) {
        this.jpaRepository = jpaRepository;
        this.jdbc = JdbcClient.create(dataSource);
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
    public Optional<Account> findByName(String name) {
        return jpaRepository.findByNameIgnoreCase(name).map(AccountMapper::toDomain);
    }

    @Override
    @Transactional
    public Account createPasswordlessWithGeneratedName(String email) {
        // Reserve the identity first so the generated handle uses the inserted account's ID.
        // Another account can claim that handle, in which case try the next sequence value.
        String normalizedEmail = Account.normalizeEmail(email);
        try {
            while (true) {
                var account = jdbc.sql("""
                        WITH candidate AS (
                            SELECT nextval(pg_get_serial_sequence('account', 'id')) AS id
                        )
                        INSERT INTO account (id, name, email) OVERRIDING SYSTEM VALUE
                        SELECT id, 'user-' || id, :email FROM candidate
                        ON CONFLICT (LOWER(name)) DO NOTHING
                        RETURNING id, name, email
                        """).param("email", normalizedEmail)
                        .query((row, _) -> Account.withoutPassword(row.getLong("id"), row.getString("name"),
                                row.getString("email"))).optional();
                if (account.isPresent()) {
                    return account.get();
                }
            }
        } catch (DuplicateKeyException exception) {
            throw new DuplicateAccountEmailException(exception);
        }
    }

    @Override
    @Transactional
    public Optional<Account> updateName(long id, String name) {
        return persistProfile(id, null, name);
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
            throw translateAccountConflict(exception);
        }
    }

    @Override
    @Transactional
    public Optional<Account> updateEmail(long id, String email) {
        return persistProfile(id, email, null);
    }

    @Override
    @Transactional
    public Optional<Account> updateProfile(long id, @Nullable String email, @Nullable String name) {
        return persistProfile(id, email, name);
    }

    private Optional<Account> persistProfile(long id, @Nullable String email, @Nullable String name) {
        return jpaRepository.findById(id).map(entity -> {
            if (email != null) {
                entity.setEmail(email);
            }
            if (name != null) {
                entity.setName(name);
            }
            flushAccount();
            return AccountMapper.toDomain(entity);
        });
    }

    private void flushAccount() {
        try {
            jpaRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw translateAccountConflict(exception);
        }
    }

    private RuntimeException translateAccountConflict(DataIntegrityViolationException exception) {
        if (exception.getCause() instanceof ConstraintViolationException violation) {
            if (UNIQUE_EMAIL_CONSTRAINT.equals(violation.getConstraintName())) {
                return new DuplicateAccountEmailException(exception);
            }
            if (UNIQUE_NAME_CONSTRAINT.equals(violation.getConstraintName())) {
                return new DuplicateAccountNameException(exception);
            }
        }
        return exception;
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
