package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.ExternalIdentityJPA;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExternalIdentityJpaRepository extends JpaRepository<ExternalIdentityJPA, ExternalIdentityJPA.Key> {
}
