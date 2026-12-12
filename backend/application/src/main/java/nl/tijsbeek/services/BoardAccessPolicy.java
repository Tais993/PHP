package nl.tijsbeek.services;

import nl.tijsbeek.exceptions.BoardNotFoundException;
import nl.tijsbeek.interfaces.repositories.BoardRepository;
import org.springframework.stereotype.Component;

@Component
public class BoardAccessPolicy {

    private final BoardRepository boards;

    public BoardAccessPolicy(BoardRepository boards) {
        this.boards = boards;
    }

    public void requireAccess(long accountId, long boardId) {
        if (!boards.existsAccessibleByAccountId(boardId, accountId)) {
            throw new BoardNotFoundException(boardId);
        }
    }

    public void requireOwnership(long accountId, long boardId) {
        if (!boards.existsByIdAndOwnerAccountId(boardId, accountId)) {
            throw new BoardNotFoundException(boardId);
        }
    }
}
