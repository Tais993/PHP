package nl.tijsbeek.dto.request;

import nl.tijsbeek.entities.BoardRole;

public record AddBoardMemberRequest(String email, String role) {

    public BoardRole boardRole() {
        return ChangeBoardRoleRequest.parseRole(role);
    }
}
