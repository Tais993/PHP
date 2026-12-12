package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.BoardStatusJPA;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BoardStatusJpaRepository
        extends JpaRepository<BoardStatusJPA, Long> {

    List<BoardStatusJPA> findAllByBoardId(long boardId);

    Optional<BoardStatusJPA> findByIdAndBoardId(long statusId, long boardId);

    @Query("""
            SELECT status FROM BoardStatusJPA status JOIN status.board board
            WHERE status.id = :statusId AND (
            """ + BoardJpaRepository.ACCESSIBLE_TO_ACCOUNT + ")")
    Optional<BoardStatusJPA> findAccessibleByAccountId(@Param("statusId") long statusId, @Param("accountId") long accountId);
}
