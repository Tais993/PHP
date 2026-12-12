package nl.tijsbeek.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;

@Entity
@Table(name = "board_access")
@IdClass(BoardMembershipJPA.Key.class)
public class BoardMembershipJPA {

    public record Key(long boardId, long accountId) implements Serializable {}

    @Id
    @Column(name = "board_id")
    private long boardId;

    @Id
    @Column(name = "account_id")
    private long accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 6)
    private BoardRole role;

    protected BoardMembershipJPA() {
        // Required by JPA
    }

    public BoardMembershipJPA(long boardId, long accountId, BoardRole role) {
        this.boardId = boardId;
        this.accountId = accountId;
        this.role = role;
    }

    public long getBoardId() {
        return boardId;
    }

    public BoardRole getRole() {
        return role;
    }

    public long getAccountId() {
        return accountId;
    }
}
