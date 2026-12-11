package nl.tijsbeek.repositories.domain;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.AccountOwnsBoardsException;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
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
    private static final String BOARD_OWNER_CONSTRAINT = "board_owner_account_id_fkey";

    private final AccountJpaRepository jpaRepository;

    public AccountRepositoryImpl(AccountJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public boolean existsById(long id) {
        return jpaRepository.existsById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Account> findByEmail(String email) {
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
    public void deleteById(long id) {
        try {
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
