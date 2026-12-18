package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.AccountNotFoundException;
import nl.tijsbeek.exceptions.DomainValidationException;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;

public interface AccountService {

    Account createAccount(String email, String encodedPassword);

    /**
     * Returns the account with the given ID.
     *
     * @throws AccountNotFoundException if the account does not exist
     */
    Account getAccount(long accountId);

    /**
     * Normalizes and replaces the account's email and returns the updated account.
     *
     * @throws DomainValidationException if the email is invalid
     * @throws AccountNotFoundException if the account does not exist
     * @throws DuplicateAccountEmailException if the normalized email is already in use by another account
     */
    Account updateEmail(long accountId, String email);

    void deleteAccount(long accountId);
}
