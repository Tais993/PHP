package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.BoardJPA;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BoardJpaRepository
        extends JpaRepository<BoardJPA, Long> {

    String ACCESSIBLE_TO_ACCOUNT = """
            board.ownerAccountId = :accountId
            OR EXISTS (SELECT 1 FROM BoardMembershipJPA membership
                       WHERE membership.boardId = board.id AND membership.accountId = :accountId)
            """;

    boolean existsByIdAndOwnerAccountId(long id, long ownerAccountId);

    @Query("SELECT COUNT(board) > 0 FROM BoardJPA board WHERE board.id = :boardId AND (" + ACCESSIBLE_TO_ACCOUNT + ")")
    boolean existsAccessibleByAccountId(@Param("boardId") long boardId, @Param("accountId") long accountId);

    @Query("SELECT board FROM BoardJPA board WHERE board.id = :boardId AND (" + ACCESSIBLE_TO_ACCOUNT + ")")
    Optional<BoardJPA> findAccessibleByAccountId(@Param("boardId") long boardId, @Param("accountId") long accountId);

    @Query("SELECT board FROM BoardJPA board WHERE " + ACCESSIBLE_TO_ACCOUNT)
    List<BoardJPA> findAllAccessibleByAccountId(@Param("accountId") long accountId);
}
