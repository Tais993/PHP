package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TaskTest {
    @ParameterizedTest
    @MethodSource("invalidTitles")
    void invalidTitleIsRejectedOnConstructionAndRename(String title) {
        // Construction checks
        assertEquals("title", assertThrows(DomainValidationException.class,
                () -> new Task(1L, title, "", null, null)).getField());
        assertEquals("title", assertThrows(DomainValidationException.class,
                () -> new Task(9L, 1L, title, "", null, null, null)).getField());

        // Modify existing task
        String originalTitle = "x".repeat(Task.MAX_TITLE_LENGTH);
        Task task = new Task(1L, originalTitle, "", null, null);

        assertEquals("title", assertThrows(DomainValidationException.class,
                () -> task.setTitle(title)).getField());
        assertEquals(originalTitle, task.getTitle());
    }

    @Test
    void boardAndDescriptionAreRequiredOnConstructionAndUpdate() {
        // Construction checks
        assertEquals("boardId", assertThrows(DomainValidationException.class,
                () -> new Task(null, "Title", "", null, null)).getField());
        assertEquals("description", assertThrows(DomainValidationException.class,
                () -> new Task(1L, "Title", null, null, null)).getField());

        // Modify existing task
        Task task = new Task(1L, "Title", "", null, null);
        assertEquals("boardId", assertThrows(DomainValidationException.class,
                () -> task.setBoardId(null)).getField());
        assertEquals("description", assertThrows(DomainValidationException.class,
                () -> task.setDescription(null)).getField());
        assertEquals(1L, task.getBoardId());
        assertEquals("", task.getDescription());
    }

    @Test
    void boardAndStatusMustMatchOnConstructionAndUpdate() {
        // Construction checks
        BoardStatus status = new BoardStatus(10L, 1L, "To do", 0);
        BoardStatus otherStatus = new BoardStatus(20L, 2L, "To do", 0);
        assertEquals("status", assertThrows(DomainValidationException.class,
                () -> new Task(1L, "Title", "", null, otherStatus)).getField());

        // Modify existing task
        Task task = new Task(1L, "Title", "", null, status);
        assertEquals("status", assertThrows(DomainValidationException.class,
                () -> task.setStatus(otherStatus)).getField());
        assertEquals("boardId", assertThrows(DomainValidationException.class,
                () -> task.setBoardId(2L)).getField());
        assertEquals(1L, task.getBoardId());
        assertSame(status, task.getStatus());
        assertEquals(10L, task.getStatusId());

        task.setStatus(null);
        task.setBoardId(2L);
        assertEquals(2L, task.getBoardId());
        assertNull(task.getStatus());
        assertNull(task.getStatusId());
    }

    @Test
    void taskCanBeConstructedWithOnlyStatusIdAndChangedWithBoardStatus() {
        Task task = new Task(1L, "Title", "", null, 10L);
        assertEquals(10L, task.getStatusId());
        assertNull(task.getStatus());
        assertEquals("boardId", assertThrows(DomainValidationException.class,
                () -> task.setBoardId(2L)).getField());

        BoardStatus otherBoardStatus = new BoardStatus(20L, 2L, "To do", 0);
        assertEquals("status", assertThrows(DomainValidationException.class,
                () -> task.setStatus(otherBoardStatus)).getField());
        assertEquals(10L, task.getStatusId());

        BoardStatus newStatus = new BoardStatus(30L, 1L, "Done", 1);
        task.setStatus(newStatus);
        assertEquals(30L, task.getStatusId());
        assertSame(newStatus, task.getStatus());

        task.setStatus(null);
        assertNull(task.getStatusId());
        assertNull(task.getStatus());
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L})
    void nonPositiveStatusIdsAreRejectedOnConstructionAndAssignment(long statusId) {
        BoardStatus invalidStatus = new BoardStatus(statusId, 1L, "To do", 0);
        assertEquals("status", assertThrows(DomainValidationException.class,
                () -> new Task(9L, 1L, "Title", "", null, null, statusId)).getField());
        assertEquals("status", assertThrows(DomainValidationException.class,
                () -> new Task(1L, "Title", "", null, invalidStatus)).getField());

        BoardStatus originalStatus = new BoardStatus(10L, 1L, "To do", 0);
        Task task = new Task(1L, "Title", "", null, originalStatus);
        assertEquals("status", assertThrows(DomainValidationException.class,
                () -> task.setStatus(invalidStatus)).getField());
        assertEquals(10L, task.getStatusId());
        assertSame(originalStatus, task.getStatus());
    }

    private static Stream<String> invalidTitles() {
        return Stream.of(null, "", " \t", "x".repeat(Task.MAX_TITLE_LENGTH + 1));
    }
}
