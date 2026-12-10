package nl.tijsbeek.services;

import nl.tijsbeek.entities.BoardStatus;
import nl.tijsbeek.exceptions.BoardNotFoundException;
import nl.tijsbeek.exceptions.BoardStatusNotFoundException;
import nl.tijsbeek.interfaces.repositories.BoardRepository;
import nl.tijsbeek.interfaces.repositories.BoardStatusRepository;
import nl.tijsbeek.interfaces.services.BoardStatusService;
import nl.tijsbeek.interfaces.services.FieldUpdate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class BoardStatusServiceImpl implements BoardStatusService {

    private final BoardStatusRepository boardStatusRepository;
    private final BoardRepository boardRepository;

    public BoardStatusServiceImpl(BoardStatusRepository boardStatusRepository, BoardRepository boardRepository) {
        this.boardStatusRepository = boardStatusRepository;
        this.boardRepository = boardRepository;
    }

    @Override
    public BoardStatus createBoardStatus(BoardStatus boardStatus) {
        Long boardId = boardStatus.getBoardId();
        if (boardId != null && !boardRepository.existsById(boardId)) {
            throw new BoardNotFoundException(boardId);
        }

        return boardStatusRepository.save(boardStatus);
    }

    @Override
    public List<BoardStatus> createBoardStatuses(List<BoardStatus> boardStatuses) {
        return boardStatusRepository.saveAll(boardStatuses);
    }

    @Override
    public Optional<BoardStatus> getBoardStatus(long boardStatusId) {
        return boardStatusRepository.findById(boardStatusId);
    }

    @Override
    public List<BoardStatus> getAllBoardStatuses() {
        return boardStatusRepository.findAll();
    }

    @Override
    public List<BoardStatus> getAllByBoardId(long boardId) {
        return boardStatusRepository.findAllByBoardId(boardId);
    }

    @Override
    public BoardStatus updateBoardStatus(long boardStatusId, FieldUpdate<String> name) {
        BoardStatus boardStatus = boardStatusRepository.findById(boardStatusId)
                .orElseThrow(() -> new BoardStatusNotFoundException(boardStatusId));

        if (name.supplied()) {
            boardStatus.setName(name.value());
        }

        return boardStatusRepository.save(boardStatus);
    }

    @Override
    public List<BoardStatus> reorderBoardStatuses(long boardId, List<Long> statusIds) {
        if (!boardRepository.existsById(boardId)) {
            throw new BoardNotFoundException(boardId);
        }
        return boardStatusRepository.saveAll(
                Ordering.reorder(statusIds,
                        boardStatusRepository.findAllByBoardId(boardId),
                        BoardStatus::getId, BoardStatus::setPosition,
                        "statusIds must contain every status on the board exactly once")
        );
    }


    @Override
    public void deleteBoardStatus(long boardStatusId) {
        boardStatusRepository.deleteById(boardStatusId);
    }
}
