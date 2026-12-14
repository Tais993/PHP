package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.entities.ExternalIdentityProvider;
import nl.tijsbeek.exceptions.DuplicateAccountEmailException;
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
     */
    long resolve(ExternalIdentityProvider provider, String subject, Supplier<Optional<String>> verifiedEmail);

    /**
     * Issues a session for the account if it still exists.
     */
    Optional<AuthenticationResult> issueSession(long accountId);
}
