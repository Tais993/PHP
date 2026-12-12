package nl.tijsbeek.services;

import nl.tijsbeek.entities.Board;
import nl.tijsbeek.entities.BoardMembership;
import nl.tijsbeek.entities.BoardRole;
import nl.tijsbeek.exceptions.BoardNotFoundException;
import nl.tijsbeek.interfaces.repositories.BoardMembershipRepository;
import nl.tijsbeek.interfaces.repositories.BoardRepository;
import nl.tijsbeek.interfaces.repositories.BoardStatusRepository;
import nl.tijsbeek.interfaces.repositories.BoardViewRepository;
import nl.tijsbeek.interfaces.services.BoardService;
import nl.tijsbeek.interfaces.services.FieldUpdate;
import nl.tijsbeek.results.AccessibleBoard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final BoardMembershipRepository memberships;

    public BoardServiceImpl(BoardRepository boardRepository, BoardViewRepository boardViewRepository,
                            BoardStatusRepository boardStatusRepository, BoardAccessPolicy access,
                            BoardMembershipRepository memberships) {
        this.boardRepository = boardRepository;
        this.boardViewRepository = boardViewRepository;
        this.boardStatusRepository = boardStatusRepository;
        this.access = access;
        this.memberships = memberships;
    }

    @Override
    @Transactional
    public AccessibleBoard createBoard(long accountId, String title, String description) {
        Board savedBoard = boardRepository.save(new Board(null, title, description));

        memberships.add(new BoardMembership(savedBoard.getId(), accountId, BoardRole.OWNER));
        boardViewRepository.save(defaultBoardView(savedBoard.getId()));
        boardStatusRepository.saveAll(defaultKanbanBoardStatuses(savedBoard.getId()));

        return new AccessibleBoard(savedBoard, BoardRole.OWNER);
    }

    @Override
    @Transactional
    public Optional<AccessibleBoard> getBoard(long accountId, long id) {
        return boardRepository.findAccessibleByAccountId(id, accountId);
    }

    @Override
    @Transactional
    public List<AccessibleBoard> getAllBoards(long accountId) {
        return boardRepository.findAllAccessibleByAccountId(accountId);
    }

    @Override
    @Transactional
    public AccessibleBoard updateBoard(long accountId, long id, FieldUpdate<String> title, FieldUpdate<String> description) {
        BoardRole role = access.requireEdit(accountId, id);
        Board board = boardRepository.findById(id).orElseThrow(() -> new BoardNotFoundException(id));

        if (title.supplied()) {
            board.changeTitle(title.value());
        }
        if (description.supplied()) {
            board.setDescription(description.value());
        }

        return new AccessibleBoard(boardRepository.save(board), role);
    }

    @Override
    @Transactional
    public void deleteBoard(long accountId, long id) {
        access.requireOwnership(accountId, id);
        boardRepository.deleteById(id);
    }
}
