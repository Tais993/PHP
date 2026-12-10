package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.BoardJPA;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BoardJpaRepository
        extends JpaRepository<BoardJPA, Long> {

    @Query("""
            SELECT board FROM BoardJPA board
            WHERE board.ownerAccountId = :accountId
               OR EXISTS (SELECT 1 FROM BoardMembershipJPA membership
                          WHERE membership.boardId = board.id AND membership.accountId = :accountId)
            """)
    List<BoardJPA> findAllAccessibleByAccountId(@Param("accountId") long accountId);
}
