package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.Board;
import nl.tijsbeek.results.AccessibleBoard;

import java.util.List;
import java.util.Optional;

public interface BoardRepository {

    boolean existsById(long id);

    boolean lockAccessibleBoard(long boardId, long accountId);

    Optional<AccessibleBoard> findAccessibleByAccountId(long boardId, long accountId);

    Optional<Board> findById(long id);

    List<Board> findAll();

    List<AccessibleBoard> findAllAccessibleByAccountId(long accountId);

    Board save(Board board);

    void deleteById(long id);
}
