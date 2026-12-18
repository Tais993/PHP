package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.entities.ExternalIdentity;
import nl.tijsbeek.entities.ExternalIdentityProvider;
import nl.tijsbeek.exceptions.AccountNotFoundException;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;
import nl.tijsbeek.exceptions.ExternalIdentityConflictException;
import nl.tijsbeek.exceptions.VerifiedEmailRequiredException;
import nl.tijsbeek.results.AuthenticationResult;

import java.util.Optional;
import java.util.function.Supplier;

public interface ExternalAuthenticationService {

    /**
     * Resolves the account linked to a provider subject, creating an account and identity on first sign-in.
     * The verified email supplier is called only when the identity is unknown.
     *
     * @throws VerifiedEmailRequiredException if first sign-in lacks a verified email
     * @throws DuplicateAccountEmailException if another account owns the verified email
     * @throws ExternalIdentityConflictException if the identity changes while sign-in is in progress
     */
    long resolve(ExternalIdentityProvider provider, String subject, String login, Supplier<Optional<String>> verifiedEmail);

    /**
     * Returns the account's identity for the provider, if linked.
     */
    Optional<ExternalIdentity> findIdentity(long accountId, ExternalIdentityProvider provider);

    /**
     * Removes the account's identity for the provider. An absent link is a no-op.
     */
    void unlink(long accountId, ExternalIdentityProvider provider);

    /**
     * Links a provider identity to an existing account or refreshes the login on the same link.
     *
     * @throws AccountNotFoundException if the account does not exist
     * @throws ExternalIdentityConflictException if the subject belongs to another account or the account has a
     *         different identity for the provider
     */
    void link(long accountId, ExternalIdentityProvider provider, String subject, String login);

    /**
     * Issues a session for the account if it still exists.
     */
    Optional<AuthenticationResult> issueSession(long accountId);
}
