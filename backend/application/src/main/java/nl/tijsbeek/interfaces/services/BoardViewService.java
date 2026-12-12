package nl.tijsbeek.interfaces.services;

import nl.tijsbeek.entities.BoardView;
import nl.tijsbeek.entities.FilterRule;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface BoardViewService {

    @Transactional
    BoardView createBoardView(long accountId, BoardView boardView);

    @Transactional
    BoardView duplicateBoardView(long accountId, long boardViewId, String boardName);

    @Transactional
    List<BoardView> getBoardViews(long accountId, long boardId);

    @Transactional
    Optional<BoardView> getBoardView(long accountId, long boardViewId);

    @Transactional
    BoardView updateBoardViewDetails(long accountId, long viewId, String name);

    @Transactional
    BoardView updateSortingOfBoardView(long accountId, long viewId, BoardView.SortBy sortBy, BoardView.SortDirection sortDirection);

    @Transactional
    BoardView replaceFilterRules(long accountId, long viewId, List<FilterRule> rules);

    @Transactional
    List<BoardView> reorderBoardViews(long accountId, long boardId, List<Long> viewIds);
}
