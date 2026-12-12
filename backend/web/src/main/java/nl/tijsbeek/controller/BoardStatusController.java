package nl.tijsbeek.controller;

import nl.tijsbeek.dto.request.CreateStatusRequest;
import nl.tijsbeek.dto.request.UpdateBoardStatusRequest;
import nl.tijsbeek.dto.response.StatusResponse;
import nl.tijsbeek.exceptions.BoardStatusNotFoundException;
import nl.tijsbeek.interfaces.services.BoardStatusService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/board-status")
public class BoardStatusController {

    private final BoardStatusService boardStatusService;

    public BoardStatusController(BoardStatusService boardStatusService) {
        this.boardStatusService = boardStatusService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StatusResponse create(@AuthenticationPrincipal Long accountId, @RequestBody final CreateStatusRequest request) {
        return StatusResponse.fromDomain(boardStatusService.createBoardStatus(accountId, request.toDomain()));
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public StatusResponse receive(@AuthenticationPrincipal Long accountId, @PathVariable long id) {
        return boardStatusService.getBoardStatus(accountId, id)
                .map(StatusResponse::fromDomain)
                .orElseThrow(() -> new BoardStatusNotFoundException(id));
    }

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public StatusResponse update(@AuthenticationPrincipal Long accountId, @PathVariable long id,
                                 @RequestBody UpdateBoardStatusRequest request) {
        return StatusResponse.fromDomain(boardStatusService.updateBoardStatus(accountId, id, request.titleToFieldUpdate()));
    }


    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long accountId, @PathVariable long id) {
        boardStatusService.deleteBoardStatus(accountId, id);
    }
}
