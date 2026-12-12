package nl.tijsbeek.results;

import nl.tijsbeek.entities.BoardRole;

public record BoardCollaborator(long accountId, String email, BoardRole role) {}
