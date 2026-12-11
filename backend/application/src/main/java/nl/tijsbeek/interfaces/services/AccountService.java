package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.entities.Account;

public interface AccountService {

    Account createAccount(String email, String encodedPassword);

    void deleteAccount(long accountId);
}
