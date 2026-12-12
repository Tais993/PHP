package nl.tijsbeek.controller;

import nl.tijsbeek.dto.request.CreateBoardRequest;
import nl.tijsbeek.dto.request.ReorderBoardStatusesRequest;
import nl.tijsbeek.dto.request.ReorderBoardViewsRequest;
import nl.tijsbeek.dto.request.UpdateBoardRequest;
import nl.tijsbeek.dto.response.BoardResponse;
import nl.tijsbeek.dto.response.BoardViewResponse;
import nl.tijsbeek.dto.response.StatusResponse;
import nl.tijsbeek.dto.response.TaskResponse;
import nl.tijsbeek.exceptions.BoardNotFoundException;
import nl.tijsbeek.interfaces.services.BoardService;
import nl.tijsbeek.interfaces.services.BoardStatusService;
import nl.tijsbeek.interfaces.services.BoardViewService;
import nl.tijsbeek.interfaces.services.TaskService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static java.util.Objects.requireNonNull;

@RestController
@RequestMapping("/boards")
public class BoardController {
    private final BoardService boardService;
    private final TaskService taskService;
    private final BoardViewService boardViewService;
    private final BoardStatusService boardStatusService;

    public BoardController(BoardService boardService, TaskService taskService, BoardViewService boardViewService,
                           BoardStatusService boardStatusService) {
        this.boardService = requireNonNull(boardService);
        this.taskService = taskService;
        this.boardViewService = boardViewService;
        this.boardStatusService = boardStatusService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BoardResponse create(@AuthenticationPrincipal Long accountId, @RequestBody CreateBoardRequest request) {
        return BoardResponse.fromDomain(boardService.createBoard(accountId, request.title(), request.description()));
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<BoardResponse> receive(@AuthenticationPrincipal Long accountId) {
        return boardService.getAllBoards(accountId)
                .stream()
                .map(BoardResponse::fromDomain)
                .toList();
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public BoardResponse receive(@AuthenticationPrincipal Long accountId, @PathVariable final long id) {
        return boardService.getBoard(accountId, id)
                .map(BoardResponse::fromDomain)
                .orElseThrow(() -> new BoardNotFoundException(id));
    }

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public BoardResponse update(@AuthenticationPrincipal Long accountId, @PathVariable final long id,
                                @RequestBody UpdateBoardRequest request) {
        return BoardResponse.fromDomain(boardService.updateBoard(
                accountId, id, request.titleToFieldUpdate(), request.descriptionToFieldUpdate()));
    }

    @GetMapping("/{boardId}/tasks")
    @ResponseStatus(HttpStatus.OK)
    public List<TaskResponse> receiveTasks(@AuthenticationPrincipal Long accountId, @PathVariable final long boardId) {
        return taskService.getAllTasksByBoardId(accountId, boardId)
                .stream()
                .map(TaskResponse::fromDomain)
                .toList();
    }

    @GetMapping("/{boardId}/status")
    @ResponseStatus(HttpStatus.OK)
    public List<StatusResponse> receiveStatus(@AuthenticationPrincipal Long accountId, @PathVariable final long boardId) {
        return boardStatusService.getAllByBoardId(accountId, boardId)
                .stream()
                .map(StatusResponse::fromDomain)
                .toList();
    }

    @PutMapping("/{boardId}/status-order")
    @ResponseStatus(HttpStatus.OK)
    public List<StatusResponse> reorderStatuses(@AuthenticationPrincipal Long accountId, @PathVariable final long boardId,
                                               @RequestBody ReorderBoardStatusesRequest request) {
        return boardStatusService.reorderBoardStatuses(accountId, boardId, request.statusIds())
                .stream()
                .map(StatusResponse::fromDomain)
                .toList();
    }

    @GetMapping("/{boardId}/views")
    @ResponseStatus(HttpStatus.OK)
    public List<BoardViewResponse> receiveViews(@AuthenticationPrincipal Long accountId, @PathVariable final long boardId) {
        return boardViewService.getBoardViews(accountId, boardId)
                .stream()
                .map(BoardViewResponse::fromDomain)
                .toList();
    }

    @PutMapping("/{boardId}/view-order")
    @ResponseStatus(HttpStatus.OK)
    public List<BoardViewResponse> reorderViews(@AuthenticationPrincipal Long accountId, @PathVariable final long boardId,
                                               @RequestBody ReorderBoardViewsRequest request) {
        return boardViewService.reorderBoardViews(accountId, boardId, request.viewIds())
                .stream()
                .map(BoardViewResponse::fromDomain)
                .toList();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long accountId, @PathVariable final long id) {
        boardService.deleteBoard(accountId, id);
    }
}
