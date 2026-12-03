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

    private Long statusId;
    private BoardStatus statusDetails;

    public Task(Long boardId, String title, String description, LocalDateTime dueDate) {
        this(boardId, title, description, dueDate, null);
    }

    public Task(Long boardId, String title, String description, LocalDateTime dueDate, BoardStatus status) {
        this(null, boardId, title, description, null, dueDate, status);
    }

    public Task(Long boardId, String title, String description, LocalDateTime dueDate, long statusId) {
        this(null, boardId, title, description, null, dueDate, statusId);
    }

    public Task(Long id, Long boardId, String title, String description, LocalDateTime createdAt, LocalDateTime dueDate, BoardStatus status) {
        this(id, boardId, title, description, createdAt, dueDate);
        this.statusDetails = requireValidStatus(boardId, status);
        this.statusId = requireValidStatusId(status == null ? null : status.getId());
    }

    /** Creates a task by status ID. Persistence checks that the status belongs to the task's board. */
    public Task(Long id, Long boardId, String title, String description, LocalDateTime createdAt, LocalDateTime dueDate, long statusId) {
        this(id, boardId, title, description, createdAt, dueDate);
        this.statusId = requireValidStatusId(statusId);
    }

    private Task(Long id, Long boardId, String title, String description, LocalDateTime createdAt, LocalDateTime dueDate) {
        this.id = id;
        this.boardId = requireValidBoardId(boardId);
        this.title = requireValidTitle(title);
        this.description = requireValidDescription(description);
        this.createdAt = createdAt;
        this.dueDate = dueDate;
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

    private static BoardStatus requireValidStatus(Long boardId, BoardStatus status) {
        if (status != null && !Objects.equals(boardId, status.getBoardId())) {
            throw new DomainValidationException("status", "Task status must belong to the task's board");
        }

        if (status != null && status.getId() == null) {
            throw new DomainValidationException("status", "Task status ID is required");
        }

        return status;
    }

    private static Long requireValidStatusId(Long statusId) {
        if (statusId != null && statusId <= 0) {
            throw new DomainValidationException("status", "Task status ID must be positive");
        }
        return statusId;
    }

    public Long getId() {
        return id;
    }

    public Long getBoardId() {
        return boardId;
    }

    public void setBoardId(Long boardId) {
        requireValidBoardId(boardId);
        if (statusId != null && !Objects.equals(this.boardId, boardId)) {
            throw new DomainValidationException("boardId", "Task status must belong to the task's board");
        }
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

    /** Returns the expanded status when available. An ID-only assignment has no status details. */
    public BoardStatus getStatus() {
        return statusDetails;
    }

    public void setStatus(BoardStatus status) {
        BoardStatus validStatus = requireValidStatus(boardId, status);
        this.statusId = requireValidStatusId(validStatus == null ? null : validStatus.getId());
        this.statusDetails = validStatus;
    }

    public Long getStatusId() {
        return statusId;
    }
}
