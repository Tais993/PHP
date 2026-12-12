package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.Board;

import java.util.List;
import java.util.Optional;

public interface BoardRepository {

    boolean existsById(long id);

    boolean existsByIdAndOwnerAccountId(long boardId, long accountId);

    boolean existsAccessibleByAccountId(long boardId, long accountId);

    Optional<Board> findAccessibleByAccountId(long boardId, long accountId);

    Optional<Board> findById(long id);

    List<Board> findAll();

    List<Board> findAllAccessibleByAccountId(long accountId);

    Board save(Board board);

    void deleteById(long id);
}
