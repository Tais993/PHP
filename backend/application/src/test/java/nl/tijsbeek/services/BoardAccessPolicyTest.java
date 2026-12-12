package nl.tijsbeek.services;

import nl.tijsbeek.entities.BoardMembership;
import nl.tijsbeek.entities.BoardRole;
import nl.tijsbeek.exceptions.BoardAccessDeniedException;
import nl.tijsbeek.exceptions.BoardNotFoundException;
import nl.tijsbeek.interfaces.repositories.BoardMembershipRepository;
import nl.tijsbeek.interfaces.repositories.BoardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BoardAccessPolicyTest {

    private static final long ACCOUNT_ID = 10L;
    private static final long BOARD_ID = 20L;

    @Mock
    private BoardRepository boards;
    @Mock
    private BoardMembershipRepository memberships;

    private BoardAccessPolicy access;

    @BeforeEach
    void setUp() {
        access = new BoardAccessPolicy(boards, memberships);
    }

    @ParameterizedTest
    @EnumSource(BoardRole.class)
    void everyRoleCanRead(BoardRole role) {
        grantRole(role);
        assertEquals(role, access.requireAccess(ACCOUNT_ID, BOARD_ID));
    }

    @ParameterizedTest
    @EnumSource(value = BoardRole.class, names = {"EDITOR", "OWNER"})
    void editorsAndOwnersCanEdit(BoardRole role) {
        when(boards.lockAccessibleBoard(BOARD_ID, ACCOUNT_ID)).thenReturn(true);
        grantRole(role);
        assertEquals(role, access.requireEdit(ACCOUNT_ID, BOARD_ID));
    }

    @Test
    void viewersCannotEdit() {
        when(boards.lockAccessibleBoard(BOARD_ID, ACCOUNT_ID)).thenReturn(true);
        grantRole(BoardRole.VIEWER);
        assertThrows(BoardAccessDeniedException.class, () -> access.requireEdit(ACCOUNT_ID, BOARD_ID));
    }

    @ParameterizedTest
    @EnumSource(value = BoardRole.class, names = {"VIEWER", "EDITOR"})
    void ownerOperationsRequireOwnerRole(BoardRole role) {
        when(boards.lockAccessibleBoard(BOARD_ID, ACCOUNT_ID)).thenReturn(true);
        grantRole(role);
        assertThrows(BoardAccessDeniedException.class, () -> access.requireOwnership(ACCOUNT_ID, BOARD_ID));
    }

    @Test
    void outsidersReceiveNotFound() {
        assertThrows(BoardNotFoundException.class, () -> access.requireAccess(ACCOUNT_ID, BOARD_ID));
        assertThrows(BoardNotFoundException.class, () -> access.requireEdit(ACCOUNT_ID, BOARD_ID));
        assertThrows(BoardNotFoundException.class, () -> access.requireOwnership(ACCOUNT_ID, BOARD_ID));
    }

    private void grantRole(BoardRole role) {
        when(memberships.find(BOARD_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(new BoardMembership(BOARD_ID, ACCOUNT_ID, role)));
    }
}
