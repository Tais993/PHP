package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.Account;

import java.util.Optional;

public interface AccountRepository {

    Optional<Account> findByEmail(String email);

    Account save(Account account);
}
