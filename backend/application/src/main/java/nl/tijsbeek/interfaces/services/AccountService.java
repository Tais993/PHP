package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.AccountNotFoundException;
import nl.tijsbeek.exceptions.DomainValidationException;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;
import nl.tijsbeek.exceptions.DuplicateAccountNameException;

public interface AccountService {

    /**
     * Creates an account with an already encoded password and returns the persisted account.
     *
     * @throws DomainValidationException if the handle, email or encoded password is invalid
     * @throws DuplicateAccountEmailException if the normalized email is already in use
     * @throws DuplicateAccountNameException if the handle is already in use
     */
    Account createAccount(String name, String email, String encodedPassword);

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

    /**
     * Replaces the account's handle and returns the updated account.
     *
     * @throws DomainValidationException if the handle is invalid
     * @throws AccountNotFoundException if the account does not exist
     * @throws DuplicateAccountNameException if the handle is already in use by another account
     */
    Account updateName(long accountId, String name);

    void deleteAccount(long accountId);
}
