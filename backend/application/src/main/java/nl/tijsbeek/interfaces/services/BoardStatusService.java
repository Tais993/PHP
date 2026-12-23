package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.inputs.FieldUpdate;
import nl.tijsbeek.entities.BoardStatus;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface BoardStatusService {

    @Transactional
    BoardStatus createBoardStatus(long accountId, BoardStatus boardStatus);

    @Transactional
    Optional<BoardStatus> getBoardStatus(long accountId, long boardStatusId);

    @Transactional
    List<BoardStatus> getAllByBoardId(long accountId, long boardId);

    @Transactional
    BoardStatus updateBoardStatus(long accountId, long boardStatusId, FieldUpdate<String> name);

    @Transactional
    List<BoardStatus> reorderBoardStatuses(long accountId, long boardId, List<Long> statusIds);

    @Transactional
    void deleteBoardStatus(long accountId, long boardStatusId);
}
