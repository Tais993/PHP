package nl.tijsbeek.repositories.domain;

import jakarta.persistence.EntityManager;
import nl.tijsbeek.entities.ExternalIdentity;
import nl.tijsbeek.entities.ExternalIdentityJPA;
import nl.tijsbeek.entities.ExternalIdentityProvider;
import nl.tijsbeek.exceptions.ExternalIdentityConflictException;
import nl.tijsbeek.interfaces.repositories.ExternalIdentityRepository;
import nl.tijsbeek.mapper.ExternalIdentityMapper;
import nl.tijsbeek.repositories.jpa.ExternalIdentityJpaRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public class ExternalIdentityRepositoryImpl implements ExternalIdentityRepository {

    private final ExternalIdentityJpaRepository jpaRepository;
    private final EntityManager entityManager;

    public ExternalIdentityRepositoryImpl(ExternalIdentityJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<ExternalIdentity> find(ExternalIdentityProvider provider, String subject) {
        return jpaRepository.findById(new ExternalIdentityJPA.Key(provider, subject))
                .map(ExternalIdentityMapper::toDomain);
    }

    @Override
    public Optional<ExternalIdentity> findByAccount(long accountId, ExternalIdentityProvider provider) {
        return jpaRepository.findByAccountIdAndProvider(accountId, provider).map(ExternalIdentityMapper::toDomain);
    }

    @Override
    @Transactional
    public void deleteByAccount(long accountId, ExternalIdentityProvider provider) {
        jpaRepository.deleteByAccount(accountId, provider);
    }

    @Override
    @Transactional
    public int updateLogin(ExternalIdentity identity) {
        return jpaRepository.updateLogin(identity.accountId(), identity.provider(), identity.subject(), identity.login());
    }

    @Override
    @Transactional
    public void add(ExternalIdentity identity) {
        try {
            entityManager.persist(ExternalIdentityMapper.toJpa(identity));
            entityManager.flush();

        } catch (ConstraintViolationException exception) {
            if ("account_identity_pkey".equals(exception.getConstraintName())
                    || "account_identity_account_provider_unique".equals(exception.getConstraintName())) {
                throw new ExternalIdentityConflictException(exception);
            }
            throw exception;
        }
    }
}
