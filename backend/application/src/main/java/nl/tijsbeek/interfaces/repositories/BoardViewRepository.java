package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.BoardView;

import java.util.List;
import java.util.Optional;

public interface BoardViewRepository {

    Optional<BoardView> findById(long id);

    Optional<BoardView> findAccessibleByAccountId(long boardViewId, long accountId);

    List<BoardView> findAll();

    List<BoardView> findAllByBoardId(long boardId);

    BoardView save(BoardView view);

    List<BoardView> saveAll(List<BoardView> views);

    void deleteById(long id);
}
