package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.Account;

import java.util.Optional;

public interface AccountRepository {

    boolean existsById(long id);

    Optional<Account> findById(long id);

    Optional<Account> findByEmail(String email);

    /**
     * This verifies the credentials of an account.
     * This includes checking if the password matches the hashed password stored in the database.
     */
    Optional<Account> findByCredentials(String email, String password);

    Account save(Account account);

    void deleteById(long id);
}
