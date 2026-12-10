package nl.tijsbeek.entities;

import nl.tijsbeek.exceptions.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BoardTest {
    @Test
    void boardCanHaveAnOwnerOrBeUnassigned() {
        assertNull(new Board(null, null, "Inbox", "").getOwnerAccountId());
        assertEquals(2L, new Board(null, 2L, "Inbox", "").getOwnerAccountId());
    }

    @ParameterizedTest
    @MethodSource("invalidTitles")
    void invalidTitleIsRejectedOnConstructionAndRename(String title) {
        // Construction checks
        assertEquals("title", assertThrows(DomainValidationException.class,
                () -> new Board(null, 1L, title, "")).getField());

        // Modify existing board
        String originalTitle = "x".repeat(Board.MAX_TITLE_LENGTH);
        Board board = new Board(null, 1L, originalTitle, "");
        assertEquals("title", assertThrows(DomainValidationException.class,
                () -> board.changeTitle(title)).getField());
        assertEquals(originalTitle, board.getTitle());
    }

    @Test
    void descriptionIsRequiredOnConstructionAndUpdate() {
        // Construction checks
        assertEquals("description", assertThrows(DomainValidationException.class,
                () -> new Board(null, 1L, "Inbox", null)).getField());

        // Modify existing board
        Board board = new Board(null, 1L, "Inbox", "");
        assertEquals("description", assertThrows(DomainValidationException.class,
                () -> board.setDescription(null)).getField());
        assertEquals("", board.getDescription());
    }

    @Test
    void statusesCanBeNewOrAlreadyLinkedToTheBoard() {
        BoardStatus newStatus = new BoardStatus(null, null, "To do", 0);
        BoardStatus linkedStatus = new BoardStatus(10L, 1L, "Done", 1);

        assertEquals(List.of(newStatus), new Board(null, 1L, "Inbox", "", List.of(newStatus)).getStatuses());
        assertEquals(List.of(linkedStatus, newStatus),
                new Board(1L, 1L, "Inbox", "", List.of(linkedStatus, newStatus)).getStatuses());
        List<BoardStatus> linkedStatuses = List.of(linkedStatus);
        assertEquals("statuses", assertThrows(DomainValidationException.class,
                () -> new Board(2L, 1L, "Inbox", "", linkedStatuses)).getField());
        assertEquals("statuses", assertThrows(DomainValidationException.class,
                () -> new Board(null, 1L, "Inbox", "", linkedStatuses)).getField());
    }

    @Test
    void statusesMustBePresentAndContainNoNullElements() {
        assertEquals("statuses", assertThrows(DomainValidationException.class,
                () -> new Board(null, 1L, "Inbox", "", null)).getField());
        assertEquals("statuses", assertThrows(DomainValidationException.class,
                () -> new Board(null, 1L, "Inbox", "", Collections.singletonList(null))).getField());
    }

    private static Stream<String> invalidTitles() {
        return Stream.of(null, "", " \t", "x".repeat(Board.MAX_TITLE_LENGTH + 1));
    }
}
