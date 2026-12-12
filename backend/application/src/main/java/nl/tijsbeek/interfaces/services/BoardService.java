package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.entities.Board;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface BoardService {

    @Transactional
    Board createBoard(long accountId, String title, String description);

    @Transactional
    Optional<Board> getBoard(long accountId, long id);

    @Transactional
    List<Board> getAllBoards(long accountId);

    @Transactional
    Board updateBoard(long accountId, long id, FieldUpdate<String> title, FieldUpdate<String> description);

    @Transactional
    void deleteBoard(long accountId, long id);
}
