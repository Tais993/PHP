package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.exceptions.AccountNotFoundException;
import nl.tijsbeek.exceptions.AccountOwnsBoardsException;
import nl.tijsbeek.exceptions.DomainValidationException;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;
import nl.tijsbeek.exceptions.DuplicateAccountNameException;
import nl.tijsbeek.inputs.FieldUpdate;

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

    /**
     * Updates the supplied email and handle together and returns the resulting account.
     * Omitted fields keep their stored values. If both fields are omitted, returns the current account without writing.
     *
     * @throws DomainValidationException if a supplied value is invalid or null
     * @throws AccountNotFoundException if the account does not exist
     * @throws DuplicateAccountEmailException if the normalized email is already in use by another account
     * @throws DuplicateAccountNameException if the handle is already in use by another account
     */
    Account updateProfile(long accountId, FieldUpdate<String> email, FieldUpdate<String> name);

    /**
     * Deletes the account with the given ID. If the account is already absent, there is nothing to delete.
     *
     * @throws AccountOwnsBoardsException if the account still owns any boards
     */
    void deleteAccount(long accountId);
}
