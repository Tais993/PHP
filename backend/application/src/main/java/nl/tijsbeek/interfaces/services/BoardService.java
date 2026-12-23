package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.inputs.FieldUpdate;
import nl.tijsbeek.results.AccessibleBoard;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface BoardService {

    @Transactional
    AccessibleBoard createBoard(long accountId, String title, String description);

    @Transactional(readOnly = true)
    Optional<AccessibleBoard> getBoard(long accountId, long id);

    @Transactional(readOnly = true)
    List<AccessibleBoard> getAllBoards(long accountId);

    @Transactional
    AccessibleBoard updateBoard(long accountId, long id, FieldUpdate<String> title, FieldUpdate<String> description);

    @Transactional
    void deleteBoard(long accountId, long id);
}
