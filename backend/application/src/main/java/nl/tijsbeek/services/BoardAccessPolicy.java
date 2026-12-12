package nl.tijsbeek.services;

import nl.tijsbeek.entities.BoardMembership;
import nl.tijsbeek.entities.BoardRole;
import nl.tijsbeek.exceptions.BoardAccessDeniedException;
import nl.tijsbeek.exceptions.BoardNotFoundException;
import nl.tijsbeek.interfaces.repositories.BoardMembershipRepository;
import nl.tijsbeek.interfaces.repositories.BoardRepository;
import org.springframework.stereotype.Component;

@Component
public class BoardAccessPolicy {

    private final BoardRepository boards;
    private final BoardMembershipRepository memberships;

    public BoardAccessPolicy(BoardRepository boards, BoardMembershipRepository memberships) {
        this.boards = boards;
        this.memberships = memberships;
    }

    public BoardRole requireAccess(long accountId, long boardId) {
        return memberships.find(boardId, accountId)
                .map(BoardMembership::role)
                .orElseThrow(() -> new BoardNotFoundException(boardId));
    }

    public BoardRole requireEdit(long accountId, long boardId) {
        BoardRole role = lockAndReadRole(accountId, boardId);
        if (role == BoardRole.VIEWER) {
            throw new BoardAccessDeniedException("Editing this board requires an Editor or Owner role");
        }
        return role;
    }

    public void requireOwnership(long accountId, long boardId) {
        if (lockAndReadRole(accountId, boardId) != BoardRole.OWNER) {
            throw new BoardAccessDeniedException("This operation requires a board Owner");
        }
    }

    private BoardRole lockAndReadRole(long accountId, long boardId) {
        // Serialize edits and role changes on the same board, then read the current role.
        if (!boards.lockAccessibleBoard(boardId, accountId)) {
            throw new BoardNotFoundException(boardId);
        }
        return requireAccess(accountId, boardId);
    }
}
