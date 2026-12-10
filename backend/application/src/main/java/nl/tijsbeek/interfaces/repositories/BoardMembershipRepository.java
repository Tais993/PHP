package nl.tijsbeek.interfaces.repositories;

import nl.tijsbeek.entities.BoardMembership;

import java.util.List;

public interface BoardMembershipRepository {

    boolean exists(long boardId, long accountId);

    List<BoardMembership> findAllByBoardId(long boardId);

    void add(BoardMembership membership);

    void delete(long boardId, long accountId);
}
