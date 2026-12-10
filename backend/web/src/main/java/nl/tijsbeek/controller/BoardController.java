package nl.tijsbeek.controller;

import nl.tijsbeek.config.BearerAuthentication;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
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
    private final BearerAuthentication authentication;

    public BoardController(BoardService boardService, TaskService taskService, BoardViewService boardViewService,
                           BoardStatusService boardStatusService, BearerAuthentication authentication) {
        this.boardService = requireNonNull(boardService);
        this.taskService = taskService;
        this.boardViewService = boardViewService;
        this.boardStatusService = boardStatusService;
        this.authentication = authentication;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BoardResponse create(
            @RequestBody CreateBoardRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization
    ) {
        long accountId = authentication.requireAccountId(authorization);
        return BoardResponse.fromDomain(boardService.createBoard(request.toDomain(accountId)));
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<BoardResponse> receive() {
        return boardService.getAllBoards()
                .stream()
                .map(BoardResponse::fromDomain)
                .toList();
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public BoardResponse receive(@PathVariable final long id) {
        return boardService.getBoard(id)
                .map(BoardResponse::fromDomain)
                .orElseThrow(() -> new BoardNotFoundException(id));
    }

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public BoardResponse update(@PathVariable final long id, @RequestBody UpdateBoardRequest request) {
        return BoardResponse.fromDomain(boardService.updateBoard(
                id, request.titleToFieldUpdate(), request.descriptionToFieldUpdate()));
    }

    @GetMapping("/{boardId}/tasks")
    @ResponseStatus(HttpStatus.OK)
    public List<TaskResponse> receiveTasks(@PathVariable final long boardId) {
        return taskService.getAllTasksByBoardId(boardId)
                .stream()
                .map(TaskResponse::fromDomain)
                .toList();
    }

    @GetMapping("/{boardId}/status")
    @ResponseStatus(HttpStatus.OK)
    public List<StatusResponse> receiveStatus(@PathVariable final long boardId) {
        return boardStatusService.getAllByBoardId(boardId)
                .stream()
                .map(StatusResponse::fromDomain)
                .toList();
    }

    @PutMapping("/{boardId}/status-order")
    @ResponseStatus(HttpStatus.OK)
    public List<StatusResponse> reorderStatuses(@PathVariable final long boardId,
                                                @RequestBody ReorderBoardStatusesRequest request) {
        return boardStatusService.reorderBoardStatuses(boardId, request.statusIds())
                .stream()
                .map(StatusResponse::fromDomain)
                .toList();
    }

    @GetMapping("/{boardId}/views")
    @ResponseStatus(HttpStatus.OK)
    public List<BoardViewResponse> receiveViews(@PathVariable final long boardId) {
        return boardViewService.getBoardViews(boardId)
                .stream()
                .map(BoardViewResponse::fromDomain)
                .toList();
    }

    @PutMapping("/{boardId}/view-order")
    @ResponseStatus(HttpStatus.OK)
    public List<BoardViewResponse> reorderViews(@PathVariable final long boardId,
                                                @RequestBody ReorderBoardViewsRequest request) {
        return boardViewService.reorderBoardViews(boardId, request.viewIds())
                .stream()
                .map(BoardViewResponse::fromDomain)
                .toList();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable final long id) {
        boardService.deleteBoard(id);
    }
}
