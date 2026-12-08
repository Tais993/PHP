package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.AccountJPA;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountJpaRepository extends JpaRepository<AccountJPA, Long> {

    Optional<AccountJPA> findByEmail(String email);
}
