package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.BoardViewJPA;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BoardViewJpaRepository
        extends JpaRepository<BoardViewJPA, Long> {

    List<BoardViewJPA> findAllByBoardIdOrderByPositionAscIdAsc(long boardId);

    @Query("""
            SELECT view FROM BoardViewJPA view JOIN view.board board
            WHERE view.id = :boardViewId AND (
            """ + BoardJpaRepository.ACCESSIBLE_TO_ACCOUNT + ")")
    Optional<BoardViewJPA> findAccessibleByAccountId(@Param("boardViewId") long boardViewId,
                                                     @Param("accountId") long accountId);
}
