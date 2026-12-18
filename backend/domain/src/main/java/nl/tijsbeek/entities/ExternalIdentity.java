package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;
import org.jspecify.annotations.Nullable;

 public record ExternalIdentity(long accountId, ExternalIdentityProvider provider, String subject, @Nullable String login) {
    public ExternalIdentity(long accountId, ExternalIdentityProvider provider, String subject) {
        this(accountId, provider, subject, null);
    }

    public ExternalIdentity {
        if (accountId <= 0) {
            throw new DomainValidationException("accountId", "A valid account is required");
        }

        if (provider == null) {
            throw new DomainValidationException("provider", "An identity provider is required");
        }

        if (subject == null || subject.isBlank()) {
            throw new DomainValidationException("subject", "A provider subject is required");
        }
    }
}
