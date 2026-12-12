package nl.tijsbeek.dto.response;

import nl.tijsbeek.entities.BoardRole;
import nl.tijsbeek.results.BoardCollaborator;

public record BoardMemberResponse(long accountId, String email, BoardRole role) {

    public static BoardMemberResponse fromDomain(BoardCollaborator collaborator) {
        return new BoardMemberResponse(collaborator.accountId(), collaborator.email(), collaborator.role());
    }
}
