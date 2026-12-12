package nl.tijsbeek.results;

import nl.tijsbeek.entities.Board;
import nl.tijsbeek.entities.BoardRole;

public record AccessibleBoard(Board board, BoardRole role) {}
