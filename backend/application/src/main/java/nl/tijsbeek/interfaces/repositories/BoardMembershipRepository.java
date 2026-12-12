package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.BoardMembership;
import nl.tijsbeek.results.BoardCollaborator;

import java.util.List;
import java.util.Optional;

public interface BoardMembershipRepository {

    Optional<BoardMembership> find(long boardId, long accountId);

    List<BoardMembership> findAllByBoardId(long boardId);

    List<BoardCollaborator> findCollaborators(long boardId);

    void add(BoardMembership membership);

    void update(BoardMembership membership);

    void delete(long boardId, long accountId);
}
