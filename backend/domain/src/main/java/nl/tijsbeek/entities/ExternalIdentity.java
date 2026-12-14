package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;

public record ExternalIdentity(long accountId, ExternalIdentityProvider provider, String subject) {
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
