package nl.tijsbeek.services;

import nl.tijsbeek.entities.Board;
import nl.tijsbeek.exceptions.BoardNotFoundException;
import nl.tijsbeek.interfaces.repositories.BoardRepository;
import nl.tijsbeek.interfaces.repositories.BoardStatusRepository;
import nl.tijsbeek.interfaces.repositories.BoardViewRepository;
import nl.tijsbeek.interfaces.services.BoardService;
import nl.tijsbeek.interfaces.services.FieldUpdate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

import static nl.tijsbeek.entities.EntityDefaults.defaultBoardView;
import static nl.tijsbeek.entities.EntityDefaults.defaultKanbanBoardStatuses;

@Service
public class BoardServiceImpl implements BoardService {

    private final BoardRepository boardRepository;
    private final BoardViewRepository boardViewRepository;
    private final BoardStatusRepository boardStatusRepository;
    private final BoardAccessPolicy access;

    public BoardServiceImpl(BoardRepository boardRepository, BoardViewRepository boardViewRepository,
                            BoardStatusRepository boardStatusRepository, BoardAccessPolicy access) {
        this.boardRepository = boardRepository;
        this.boardViewRepository = boardViewRepository;
        this.boardStatusRepository = boardStatusRepository;
        this.access = access;
    }

    @Override
    public Board createBoard(long accountId, String title, String description) {
        Board savedBoard = boardRepository.save(new Board(null, accountId, title, description));

        boardViewRepository.save(defaultBoardView(savedBoard.getId()));
        boardStatusRepository.saveAll(defaultKanbanBoardStatuses(savedBoard.getId()));

        return savedBoard;
    }

    @Override
    public Optional<Board> getBoard(long accountId, long id) {
        return boardRepository.findAccessibleByAccountId(id, accountId);
    }

    @Override
    public List<Board> getAllBoards(long accountId) {
        return boardRepository.findAllAccessibleByAccountId(accountId);
    }

    @Override
    public Board updateBoard(long accountId, long id, FieldUpdate<String> title, FieldUpdate<String> description) {
        Board board = getBoard(accountId, id).orElseThrow(() -> new BoardNotFoundException(id));

        if (title.supplied()) {
            board.changeTitle(title.value());
        }
        if (description.supplied()) {
            board.setDescription(description.value());
        }

        return boardRepository.save(board);
    }

    @Override
    public void deleteBoard(long accountId, long id) {
        access.requireOwnership(accountId, id);
        boardRepository.deleteById(id);
    }
}
