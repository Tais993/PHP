package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.ExternalIdentityJPA;
import nl.tijsbeek.entities.ExternalIdentityProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ExternalIdentityJpaRepository extends JpaRepository<ExternalIdentityJPA, ExternalIdentityJPA.Key> {
    Optional<ExternalIdentityJPA> findByAccountIdAndProvider(long accountId, ExternalIdentityProvider provider);

    @Modifying
    @Query("delete from ExternalIdentityJPA i where i.accountId = :accountId and i.provider = :provider")
    void deleteByAccount(@Param("accountId") long accountId, @Param("provider") ExternalIdentityProvider provider);

    @Modifying
    @Query("""
            update ExternalIdentityJPA i set i.login = :login
            where i.accountId = :accountId and i.provider = :provider and i.subject = :subject
            """)
    int updateLogin(@Param("accountId") long accountId, @Param("provider") ExternalIdentityProvider provider,
                    @Param("subject") String subject, @Param("login") String login);
}
