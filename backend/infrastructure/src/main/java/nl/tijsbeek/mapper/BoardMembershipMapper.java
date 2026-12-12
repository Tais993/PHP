package nl.tijsbeek.mapper;

import nl.tijsbeek.entities.BoardMembership;
import nl.tijsbeek.entities.BoardMembershipJPA;

public class BoardMembershipMapper {
    private BoardMembershipMapper() {}

    public static BoardMembership toDomain(BoardMembershipJPA entity) {
        return new BoardMembership(entity.getBoardId(), entity.getAccountId(), entity.getRole());
    }

    public static BoardMembershipJPA toJpa(BoardMembership membership) {
        return new BoardMembershipJPA(membership.boardId(), membership.accountId(), membership.role());
    }
}
