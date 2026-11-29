package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;

import java.time.LocalDateTime;
import java.util.Objects;

public class Task {
    public static final int MAX_TITLE_LENGTH = 255;

    private final Long id;
    private Long boardId;
    private String title;
    private String description;
    private final LocalDateTime createdAt;
    private LocalDateTime dueDate;
    private BoardStatus status;

    public Task(Long boardId, String title, String description, LocalDateTime dueDate, BoardStatus status) {
        this(null, boardId, title, description, null, dueDate, status);
    }

    public Task(Long id, Long boardId, String title, String description, LocalDateTime createdAt, LocalDateTime dueDate, BoardStatus status) {
        this.id = id;
        this.boardId = requireValidBoardId(boardId);
        this.title = requireValidTitle(title);
        this.description = requireValidDescription(description);
        this.createdAt = createdAt;
        this.dueDate = dueDate;
        this.status = requireValidStatus(boardId, status, "status");
    }


    private static String requireValidTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new DomainValidationException("title", "Task title is required");
        }
        if (title.length() > MAX_TITLE_LENGTH) {
            throw new DomainValidationException("title",
                    "Task title cannot exceed " + MAX_TITLE_LENGTH + " characters");
        }
        return title;
    }

    private static Long requireValidBoardId(Long boardId) {
        if (boardId == null) {
            throw new DomainValidationException("boardId", "Task board ID is required");
        }
        return boardId;
    }

    private static String requireValidDescription(String description) {
        if (description == null) {
            throw new DomainValidationException("description", "Task description is required");
        }
        return description;
    }

    private static BoardStatus requireValidStatus(Long boardId, BoardStatus status, String field) {
        if (status != null && !Objects.equals(boardId, status.getBoardId())) {
            throw new DomainValidationException(field, "Task status must belong to the task's board");
        }
        return status;
    }


    public Long getId() {
        return id;
    }

    public Long getBoardId() {
        return boardId;
    }

    public void setBoardId(Long boardId) {
        requireValidStatus(requireValidBoardId(boardId), status, "boardId");
        this.boardId = boardId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String newTitle) {
        this.title = requireValidTitle(newTitle);
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = requireValidDescription(description);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDateTime dueDate) {
        this.dueDate = dueDate;
    }

    public BoardStatus getStatus() {
        return status;
    }

    public void setStatus(BoardStatus status) {
        this.status = requireValidStatus(boardId, status, "status");
    }
}
