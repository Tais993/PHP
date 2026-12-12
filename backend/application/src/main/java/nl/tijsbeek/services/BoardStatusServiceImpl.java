package nl.tijsbeek.services;

import nl.tijsbeek.entities.BoardStatus;
import nl.tijsbeek.exceptions.BoardStatusNotFoundException;
import nl.tijsbeek.interfaces.repositories.BoardStatusRepository;
import nl.tijsbeek.interfaces.services.BoardStatusService;
import nl.tijsbeek.interfaces.services.FieldUpdate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class BoardStatusServiceImpl implements BoardStatusService {

    private final BoardStatusRepository boardStatusRepository;
    private final BoardAccessPolicy access;

    public BoardStatusServiceImpl(BoardStatusRepository boardStatusRepository, BoardAccessPolicy access) {
        this.boardStatusRepository = boardStatusRepository;
        this.access = access;
    }

    @Transactional
    @Override
    public BoardStatus createBoardStatus(long accountId, BoardStatus boardStatus) {
        access.requireEdit(accountId, boardStatus.getBoardId());

        return boardStatusRepository.save(boardStatus);
    }

    @Override
    public Optional<BoardStatus> getBoardStatus(long accountId, long boardStatusId) {
        return boardStatusRepository.findAccessibleByAccountId(boardStatusId, accountId);
    }

    @Override
    public List<BoardStatus> getAllByBoardId(long accountId, long boardId) {
        access.requireAccess(accountId, boardId);
        return boardStatusRepository.findAllByBoardId(boardId);
    }

    @Transactional
    @Override
    public BoardStatus updateBoardStatus(long accountId, long boardStatusId, FieldUpdate<String> name) {
        BoardStatus boardStatus = getBoardStatus(accountId, boardStatusId)
                .orElseThrow(() -> new BoardStatusNotFoundException(boardStatusId));
        access.requireEdit(accountId, boardStatus.getBoardId());

        if (name.supplied()) {
            boardStatus.setName(name.value());
        }

        return boardStatusRepository.save(boardStatus);
    }

    @Transactional
    @Override
    public List<BoardStatus> reorderBoardStatuses(long accountId, long boardId, List<Long> statusIds) {
        access.requireEdit(accountId, boardId);
        return boardStatusRepository.saveAll(
                Ordering.reorder(statusIds,
                        boardStatusRepository.findAllByBoardId(boardId),
                        BoardStatus::getId, BoardStatus::setPosition,
                        "statusIds must contain every status on the board exactly once")
        );
    }


    @Transactional
    @Override
    public void deleteBoardStatus(long accountId, long boardStatusId) {
        BoardStatus status = getBoardStatus(accountId, boardStatusId)
                .orElseThrow(() -> new BoardStatusNotFoundException(boardStatusId));
        access.requireEdit(accountId, status.getBoardId());
        boardStatusRepository.deleteById(boardStatusId);
    }
}
