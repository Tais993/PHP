package nl.tijsbeek.mapper;

import nl.tijsbeek.entities.BoardStatus;
import nl.tijsbeek.entities.Task;
import nl.tijsbeek.entities.TaskJPA;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public class TaskMapper {
    private TaskMapper() {}

    public static @NonNull Task toDomain(@NonNull TaskJPA entity, @Nullable BoardStatus status) {
        Long statusId = entity.getStatusId();
        if (status == null && statusId != null) {
            return new Task(
                    entity.getId(),
                    entity.getBoardId(),
                    entity.getTitle(),
                    entity.getDescription(),
                    entity.getCreatedAt(),
                    entity.getDueDate(),
                    statusId
            );
        }

        return new Task(
                entity.getId(),
                entity.getBoardId(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getCreatedAt(),
                entity.getDueDate(),
                status
        );
    }

    public static @NonNull TaskJPA toJpa(@NonNull Task task) {
        return new TaskJPA(
                task.getId(),
                task.getBoardId(),
                task.getTitle(),
                task.getDescription(),
                task.getCreatedAt(),
                task.getDueDate(),
                task.getStatusId()
        );
    }
}
