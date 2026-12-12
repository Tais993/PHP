package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;

public record BoardMembership(long boardId, long accountId, BoardRole role) {
    public BoardMembership {
        if (role == null) {
            throw new DomainValidationException("role", "A board role is required");
        }
        if (boardId <= 0) {
            throw new DomainValidationException("boardId", "A valid board is required");
        }
        if (accountId <= 0) {
            throw new DomainValidationException("accountId", "A valid member account is required");
        }
    }
}
