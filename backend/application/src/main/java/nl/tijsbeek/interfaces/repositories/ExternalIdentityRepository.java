package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.ExternalIdentity;
import nl.tijsbeek.entities.ExternalIdentityProvider;

import java.util.Optional;

public interface ExternalIdentityRepository {
    Optional<ExternalIdentity> find(ExternalIdentityProvider provider, String subject);

    Optional<ExternalIdentity> findByAccount(long accountId, ExternalIdentityProvider provider);

    void deleteByAccount(long accountId, ExternalIdentityProvider provider);

    int updateLogin(ExternalIdentity identity);

    void add(ExternalIdentity identity);
}
