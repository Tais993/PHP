package nl.tijsbeek.services;

import nl.tijsbeek.entities.BoardView;
import nl.tijsbeek.entities.FilterRule;
import nl.tijsbeek.exceptions.BoardViewNotFoundException;
import nl.tijsbeek.exceptions.DomainValidationException;
import nl.tijsbeek.exceptions.InvalidFilterRulesException;
import nl.tijsbeek.interfaces.repositories.BoardStatusRepository;
import nl.tijsbeek.interfaces.repositories.BoardViewRepository;
import nl.tijsbeek.interfaces.services.BoardViewService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class BoardViewServiceImpl implements BoardViewService {

    private final BoardViewRepository boardViewRepository;
    private final BoardStatusRepository boardStatusRepository;
    private final BoardAccessPolicy access;

    public BoardViewServiceImpl(BoardViewRepository boardViewRepository, BoardStatusRepository boardStatusRepository,
                                BoardAccessPolicy access) {
        this.boardViewRepository = boardViewRepository;
        this.boardStatusRepository = boardStatusRepository;
        this.access = access;
    }

    @Override
    public List<BoardView> getBoardViews(long accountId, long boardId) {
        access.requireAccess(accountId, boardId);
        return boardViewRepository.findAllByBoardId(boardId);
    }

    @Transactional
    @Override
    public List<BoardView> reorderBoardViews(long accountId, long boardId, List<Long> viewIds) {
        access.requireEdit(accountId, boardId);

        return boardViewRepository.saveAll(
                Ordering.reorder(viewIds,
                        boardViewRepository.findAllByBoardId(boardId),
                        BoardView::getId, BoardView::setPosition,
                        "viewIds must contain every view on the board exactly once"
                ));
    }

    @Override
    public Optional<BoardView> getBoardView(long accountId, long boardViewId) {
        return boardViewRepository.findAccessibleByAccountId(boardViewId, accountId);
    }

    @Transactional
    @Override
    public BoardView createBoardView(long accountId, BoardView boardView) {
        Long boardId = boardView.getBoardId();
        if (boardId == null) {
            throw new DomainValidationException("boardId", "Board ID is required");
        }
        access.requireEdit(accountId, boardId);

        return boardViewRepository.save(boardView);
    }

    @Transactional
    @Override
    public BoardView duplicateBoardView(long accountId, long boardViewId, String boardName) {
        return boardViewRepository.save(requireEditableView(accountId, boardViewId).duplicate(boardName));
    }

    @Transactional
    @Override
    public BoardView updateBoardViewDetails(long accountId, long viewId, String name) {
        BoardView boardView = requireEditableView(accountId, viewId);

        boardView.setName(name);

        return boardViewRepository.save(boardView);
    }

    @Transactional
    @Override
    public BoardView updateSortingOfBoardView(long accountId, long viewId, BoardView.SortBy sortBy, BoardView.SortDirection sortDirection) {
        BoardView boardView = requireEditableView(accountId, viewId);

        boardView.setSortBy(sortBy);
        boardView.setSortDirection(sortDirection);

        return boardViewRepository.save(boardView);
    }

    @Transactional
    @Override
    public BoardView replaceFilterRules(long accountId, long viewId, List<FilterRule> rules) {
        BoardView view = requireEditableView(accountId, viewId);

        List<FilterRule> replacement = List.copyOf(rules);

        List<Long> statusIds = replacement.stream()
                .filter(rule -> rule.field() == FilterRule.FilterField.STATUS)
                .flatMap(rule -> rule.values().stream())
                .map(Long::parseLong)
                .distinct()
                .toList();

        for (long statusId : statusIds) {
            if (boardStatusRepository.findByIdAndBoardId(statusId, view.getBoardId()).isEmpty()) {
                throw new InvalidFilterRulesException(
                        "Status " + statusId + " does not exist on board " + view.getBoardId()
                );
            }
        }

        view.setFilterRules(replacement);
        return boardViewRepository.save(view);
    }

    private BoardView requireEditableView(long accountId, long viewId) {
        BoardView view = getBoardView(accountId, viewId)
                .orElseThrow(() -> new BoardViewNotFoundException(viewId));
        access.requireEdit(accountId, view.getBoardId());
        return view;
    }
}
