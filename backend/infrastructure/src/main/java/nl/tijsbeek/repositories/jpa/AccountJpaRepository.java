package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.AccountJPA;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AccountJpaRepository extends JpaRepository<AccountJPA, Long> {

    @Query("select a from AccountJPA a where lower(a.name) = lower(:name)")
    Optional<AccountJPA> findByNameIgnoreCase(@Param("name") String name);

    Optional<AccountJPA> findByEmail(String email);

    @Modifying
    @Query(value = "DELETE FROM board_access WHERE account_id = :accountId AND role <> 'OWNER'", nativeQuery = true)
    void removeNonOwnerMemberships(@Param("accountId") long accountId);
}
