package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;

import java.util.List;
import java.util.Objects;

public class Board {
    public static final int MAX_TITLE_LENGTH = 255;

    private final Long id;
    private final Long ownerAccountId;
    private String title;
    private String description;
    private final List<BoardStatus> statuses;

    public Board(Long id, Long ownerAccountId, String title, String description) {
        this(id, ownerAccountId, title, description, List.of());
    }

    public Board(Long id, Long ownerAccountId, String title, String description, List<BoardStatus> statuses) {
        this.id = id;
        this.ownerAccountId = ownerAccountId;
        this.title = requireValidTitle(title);
        this.description = requireValidDescription(description);
        this.statuses = requireValidStatuses(id, statuses);
    }


    public void changeTitle(String newTitle) {
        this.title = requireValidTitle(newTitle);
    }

    private static String requireValidTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new DomainValidationException("title", "Board title is required");
        }
        if (title.length() > MAX_TITLE_LENGTH) {
            throw new DomainValidationException("title",
                    "Board title cannot exceed " + MAX_TITLE_LENGTH + " characters");
        }
        return title;
    }

    private static List<BoardStatus> requireValidStatuses(Long boardId, List<BoardStatus> statuses) {
        if (statuses == null || statuses.stream().anyMatch(Objects::isNull)) {
            throw new DomainValidationException("statuses", "Board statuses must be a list of statuses");
        }
        List<BoardStatus> copy = List.copyOf(statuses);
        for (BoardStatus status : copy) {
            Long statusBoardId = status.getBoardId();
            if (statusBoardId != null && !statusBoardId.equals(boardId)) {
                throw new DomainValidationException("statuses", "Board status must belong to the board");
            }
        }
        return copy;
    }


    public Long getId() {
        return id;
    }

    public Long getOwnerAccountId() {
        return ownerAccountId;
    }

    public String getTitle() {
        return title;
    }


    public String getDescription() {
        return description;
    }

    public List<BoardStatus> getStatuses() {
        return statuses;
    }

    public void setDescription(String description) {
        this.description = requireValidDescription(description);
    }

    private static String requireValidDescription(String description) {
        if (description == null) {
            throw new DomainValidationException("description", "Board description is required");
        }
        return description;
    }
}
