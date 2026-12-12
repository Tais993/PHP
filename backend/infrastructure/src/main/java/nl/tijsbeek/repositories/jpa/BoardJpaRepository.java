package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.BoardJPA;
import nl.tijsbeek.entities.BoardRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BoardJpaRepository
        extends JpaRepository<BoardJPA, Long> {

    String ACCESSIBLE_TO_ACCOUNT = """
            EXISTS (SELECT 1 FROM BoardMembershipJPA membership
                    WHERE membership.boardId = board.id AND membership.accountId = :accountId)
            """;

    String ACCESSIBLE_BOARDS = """
            SELECT board AS board, membership.role AS role FROM BoardJPA board
            JOIN BoardMembershipJPA membership ON membership.boardId = board.id
            WHERE membership.accountId = :accountId
            """;

    interface AccessibleBoardProjection {
        BoardJPA getBoard();
        BoardRole getRole();
    }

    @Query(value = """
            SELECT board.id FROM board JOIN board_access membership ON membership.board_id = board.id
            WHERE board.id = :boardId AND membership.account_id = :accountId FOR UPDATE OF board
            """, nativeQuery = true)
    Optional<Long> lockAccessibleBoard(@Param("boardId") long boardId, @Param("accountId") long accountId);

    @Query(ACCESSIBLE_BOARDS + " AND board.id = :boardId")
    Optional<AccessibleBoardProjection> findAccessibleByAccountId(@Param("boardId") long boardId,
                                                                   @Param("accountId") long accountId);

    @Query(ACCESSIBLE_BOARDS)
    List<AccessibleBoardProjection> findAllAccessibleByAccountId(@Param("accountId") long accountId);
}
