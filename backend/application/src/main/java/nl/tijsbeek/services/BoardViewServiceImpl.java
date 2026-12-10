package nl.tijsbeek.services;

import nl.tijsbeek.entities.BoardView;
import nl.tijsbeek.entities.FilterRule;
import nl.tijsbeek.exceptions.BoardNotFoundException;
import nl.tijsbeek.exceptions.BoardViewNotFoundException;
import nl.tijsbeek.exceptions.InvalidFilterRulesException;
import nl.tijsbeek.interfaces.repositories.BoardRepository;
import nl.tijsbeek.interfaces.repositories.BoardStatusRepository;
import nl.tijsbeek.interfaces.repositories.BoardViewRepository;
import nl.tijsbeek.interfaces.services.BoardViewService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class BoardViewServiceImpl implements BoardViewService {

    private final BoardViewRepository boardViewRepository;
    private final BoardStatusRepository boardStatusRepository;
    private final BoardRepository boardRepository;

    public BoardViewServiceImpl(BoardViewRepository boardViewRepository, BoardStatusRepository boardStatusRepository,
                                BoardRepository boardRepository) {
        this.boardViewRepository = boardViewRepository;
        this.boardStatusRepository = boardStatusRepository;
        this.boardRepository = boardRepository;
    }

    @Override
    public List<BoardView> getBoardViews(long boardId) {
        return boardViewRepository.findAllByBoardId(boardId);
    }

    @Override
    public List<BoardView> reorderBoardViews(long boardId, List<Long> viewIds) {
        if (!boardRepository.existsById(boardId)) {
            throw new BoardNotFoundException(boardId);
        }

        return boardViewRepository.saveAll(
                Ordering.reorder(viewIds,
                        boardViewRepository.findAllByBoardId(boardId),
                        BoardView::getId, BoardView::setPosition,
                        "viewIds must contain every view on the board exactly once"
                ));
    }

    @Override
    public void deleteBoardView(long boardViewId) {
        boardViewRepository.deleteById(boardViewId);
    }

    @Override
    public Optional<BoardView> getBoardView(long boardViewId) {
        return boardViewRepository.findById(boardViewId);
    }

    @Override
    public BoardView createBoardView(BoardView boardView) {
        Long boardId = boardView.getBoardId();
        if (boardId != null && !boardRepository.existsById(boardId)) {
            throw new BoardNotFoundException(boardId);
        }

        return boardViewRepository.save(boardView);
    }

    @Override
    public BoardView duplicateBoardView(long boardViewId, String boardName) {
        return boardViewRepository.save(
                boardViewRepository.findById(boardViewId)
                        .orElseThrow(() -> new BoardViewNotFoundException(boardViewId))
                        .duplicate(boardName));
    }

    @Override
    public BoardView updateBoardView(BoardView boardView) {
        return boardViewRepository.save(boardView);
    }

    @Override
    public BoardView updateBoardViewDetails(long viewId, String name) {
        BoardView boardView = boardViewRepository.findById(viewId)
                .orElseThrow(() -> new BoardViewNotFoundException(viewId));

        boardView.setName(name);

        return updateBoardView(boardView);
    }

    @Override
    public BoardView updateSortingOfBoardView(long viewId, BoardView.SortBy sortBy, BoardView.SortDirection sortDirection) {
        BoardView boardView = boardViewRepository.findById(viewId)
                .orElseThrow(() -> new BoardViewNotFoundException(viewId));

        boardView.setSortBy(sortBy);
        boardView.setSortDirection(sortDirection);

        return boardViewRepository.save(boardView);
    }

    @Override
    public BoardView replaceFilterRules(long viewId, List<FilterRule> rules) {
        BoardView view = boardViewRepository.findById(viewId)
                .orElseThrow(() -> new BoardViewNotFoundException(viewId));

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
}
