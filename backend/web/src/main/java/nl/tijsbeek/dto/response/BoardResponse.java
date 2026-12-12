package nl.tijsbeek.dto.response;

import nl.tijsbeek.entities.Board;
import nl.tijsbeek.entities.BoardRole;
import nl.tijsbeek.results.AccessibleBoard;
import org.jspecify.annotations.NonNull;

public record BoardResponse(
        Long id,
        String title,
        String description,
        BoardRole role) {


    public static @NonNull BoardResponse fromDomain(@NonNull AccessibleBoard accessible) {
        Board board = accessible.board();
        return new BoardResponse(
                board.getId(),
                board.getTitle(),
                board.getDescription(),
                accessible.role()
        );
    }
}
