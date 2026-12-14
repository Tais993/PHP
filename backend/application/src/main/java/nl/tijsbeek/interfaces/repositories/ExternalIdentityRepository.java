package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.ExternalIdentity;
import nl.tijsbeek.entities.ExternalIdentityProvider;

import java.util.Optional;

public interface ExternalIdentityRepository {
    Optional<ExternalIdentity> find(ExternalIdentityProvider provider, String subject);

    void add(ExternalIdentity identity);
}
