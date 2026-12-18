package nl.tijsbeek.mapper;

import nl.tijsbeek.entities.ExternalIdentity;
import nl.tijsbeek.entities.ExternalIdentityJPA;

public class ExternalIdentityMapper {
    private ExternalIdentityMapper() {}

    public static ExternalIdentity toDomain(ExternalIdentityJPA entity) {
        return new ExternalIdentity(entity.getAccountId(), entity.getProvider(), entity.getSubject(), entity.getLogin());
    }

    public static ExternalIdentityJPA toJpa(ExternalIdentity identity) {
        return new ExternalIdentityJPA(identity.accountId(), identity.provider(), identity.subject(), identity.login());
    }
}
