package nl.tijsbeek.services;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.entities.BoardMembership;
import nl.tijsbeek.entities.BoardRole;
import nl.tijsbeek.exceptions.BoardMembershipConflictException;
import nl.tijsbeek.exceptions.BoardMembershipNotFoundException;
import nl.tijsbeek.interfaces.repositories.AccountRepository;
import nl.tijsbeek.interfaces.repositories.BoardMembershipRepository;
import nl.tijsbeek.results.BoardCollaborator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BoardMembershipService {

    private final BoardAccessPolicy access;
    private final BoardMembershipRepository memberships;
    private final AccountRepository accounts;

    public BoardMembershipService(BoardAccessPolicy access, BoardMembershipRepository memberships,
                                  AccountRepository accounts) {
        this.access = access;
        this.memberships = memberships;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public List<BoardCollaborator> list(long actorId, long boardId) {
        access.requireAccess(actorId, boardId);
        return memberships.findCollaborators(boardId);
    }

    @Transactional
    public BoardCollaborator add(long actorId, long boardId, String email, BoardRole role) {
        access.requireOwnership(actorId, boardId);
        Account account = accounts.findByEmail(email)
                .orElseThrow(() -> new BoardMembershipNotFoundException("No account found for that email"));
        if (memberships.find(boardId, account.getId()).isPresent()) {
            throw new BoardMembershipConflictException("That account already belongs to this board");
        }

        memberships.add(new BoardMembership(boardId, account.getId(), role));
        return new BoardCollaborator(account.getId(), account.getEmail(), role);
    }

    @Transactional
    public void changeRole(long actorId, long boardId, long memberId, BoardRole role) {
        access.requireOwnership(actorId, boardId);
        BoardMembership member = requireMember(boardId, memberId);
        if (role != BoardRole.OWNER) {
            requireAnotherOwner(member);
        }
        memberships.update(new BoardMembership(boardId, memberId, role));
    }

    @Transactional
    public void remove(long actorId, long boardId, long memberId) {
        access.requireOwnership(actorId, boardId);
        requireAnotherOwner(requireMember(boardId, memberId));
        memberships.delete(boardId, memberId);
    }

    private BoardMembership requireMember(long boardId, long memberId) {
        return memberships.find(boardId, memberId)
                .orElseThrow(() -> new BoardMembershipNotFoundException("Board collaborator was not found"));
    }

    private void requireAnotherOwner(BoardMembership member) {
        if (member.role() == BoardRole.OWNER && memberships.findAllByBoardId(member.boardId()).stream()
                .noneMatch(other -> other.role() == BoardRole.OWNER && other.accountId() != member.accountId())) {
            throw new BoardMembershipConflictException("The board must have at least one Owner");
        }
    }
}
