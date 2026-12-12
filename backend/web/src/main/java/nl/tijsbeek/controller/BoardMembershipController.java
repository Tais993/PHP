package nl.tijsbeek.controller;

import nl.tijsbeek.dto.request.AddBoardMemberRequest;
import nl.tijsbeek.dto.request.ChangeBoardRoleRequest;
import nl.tijsbeek.dto.response.BoardMemberResponse;
import nl.tijsbeek.services.BoardMembershipService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/boards/{boardId}/members")
public class BoardMembershipController {

    private final BoardMembershipService memberships;

    public BoardMembershipController(BoardMembershipService memberships) {
        this.memberships = memberships;
    }

    @GetMapping
    public List<BoardMemberResponse> list(@AuthenticationPrincipal Long accountId, @PathVariable long boardId) {
        return memberships.list(accountId, boardId).stream().map(BoardMemberResponse::fromDomain).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BoardMemberResponse add(@AuthenticationPrincipal Long accountId, @PathVariable long boardId,
                                   @RequestBody AddBoardMemberRequest request) {
        return BoardMemberResponse.fromDomain(memberships.add(accountId, boardId, request.email(), request.boardRole()));
    }

    @PatchMapping("/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeRole(@AuthenticationPrincipal Long accountId, @PathVariable long boardId,
                           @PathVariable long memberId, @RequestBody ChangeBoardRoleRequest request) {
        memberships.changeRole(accountId, boardId, memberId, request.boardRole());
    }

    @DeleteMapping("/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Long accountId, @PathVariable long boardId,
                       @PathVariable long memberId) {
        memberships.remove(accountId, boardId, memberId);
    }
}
