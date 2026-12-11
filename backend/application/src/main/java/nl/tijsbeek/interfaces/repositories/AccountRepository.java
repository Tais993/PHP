package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.Account;

import java.util.Optional;

public interface AccountRepository {

    boolean existsById(long id);

    Optional<Account> findByEmail(String email);

    Account save(Account account);

    void deleteById(long id);
}
