package nl.tijsbeek.dto.request;

import nl.tijsbeek.entities.BoardRole;
import nl.tijsbeek.exceptions.DomainValidationException;

public record ChangeBoardRoleRequest(String role) {

    public BoardRole boardRole() {
        return parseRole(role);
    }

    static BoardRole parseRole(String role) {
        if (role != null) {
            for (BoardRole allowed : BoardRole.values()) {
                if (allowed.name().equals(role)) {
                    return allowed;
                }
            }
        }
        throw new DomainValidationException("role", "Role must be VIEWER, EDITOR, or OWNER");
    }
}
