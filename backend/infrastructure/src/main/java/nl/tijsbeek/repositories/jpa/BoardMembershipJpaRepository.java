package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.BoardMembershipJPA;
import nl.tijsbeek.results.BoardCollaborator;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BoardMembershipJpaRepository extends JpaRepository<BoardMembershipJPA, BoardMembershipJPA.Key> {

    List<BoardMembershipJPA> findAllByBoardIdOrderByAccountId(long boardId);

    @Query("""
            SELECT new nl.tijsbeek.results.BoardCollaborator(membership.accountId, account.email, membership.role)
            FROM BoardMembershipJPA membership JOIN AccountJPA account ON account.id = membership.accountId
            WHERE membership.boardId = :boardId ORDER BY membership.accountId
            """)
    List<BoardCollaborator> findCollaborators(@Param("boardId") long boardId);
}
