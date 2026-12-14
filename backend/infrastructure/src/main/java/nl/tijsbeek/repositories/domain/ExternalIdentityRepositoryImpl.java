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
    @Transactional
    public void add(ExternalIdentity identity) {
        try {
            entityManager.persist(ExternalIdentityMapper.toJpa(identity));
            entityManager.flush();

        } catch (ConstraintViolationException exception) {
            if ("account_identity_pkey".equals(exception.getConstraintName())) {
                throw new ExternalIdentityConflictException(exception);
            }
            throw exception;
        }
    }
}
