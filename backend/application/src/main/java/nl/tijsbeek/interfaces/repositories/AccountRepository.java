package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.Account;

import java.util.Optional;

public interface AccountRepository {

    boolean existsById(long id);

    Optional<Account> findById(long id);

    Optional<Account> findByName(String name);

    Account createPasswordlessWithGeneratedName(String email);

    Optional<Account> updateName(long id, String name);

    Optional<Account> findByEmail(String email);

    Optional<Account> findByCredentials(String email, String password);

    Account save(Account account);

    Optional<Account> updateEmail(long id, String email);

    void deleteById(long id);
}
