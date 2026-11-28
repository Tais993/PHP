package nl.tijsbeek.dto.response;

import nl.tijsbeek.entities.BoardStatus;
import nl.tijsbeek.entities.Task;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;

public record TaskResponse(
        Long id,
        Long boardId,
        String title,
        String description,
        LocalDateTime createdAt,
        LocalDateTime dueDate,
        @Nullable StatusResponse status) {

    public static @NonNull TaskResponse fromDomain(@NonNull Task task) {
        BoardStatus status = task.getStatus();
        return new TaskResponse(
                task.getId(),
                task.getBoardId(),
                task.getTitle(),
                task.getDescription(),
                task.getCreatedAt(),
                task.getDueDate(),
                status == null ? null : StatusResponse.fromDomain(status)
        );
    }
}
