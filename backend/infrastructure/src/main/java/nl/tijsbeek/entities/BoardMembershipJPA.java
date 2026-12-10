package nl.tijsbeek.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;

@Entity
@Table(name = "board_member")
@IdClass(BoardMembershipJPA.Key.class)
public class BoardMembershipJPA {

    public record Key(long boardId, long accountId) implements Serializable {}

    @Id
    @Column(name = "board_id")
    private long boardId;

    @Id
    @Column(name = "account_id")
    private long accountId;

    protected BoardMembershipJPA() {
        // Required by JPA
    }

    public BoardMembershipJPA(long boardId, long accountId) {
        this.boardId = boardId;
        this.accountId = accountId;
    }

    public long getBoardId() {
        return boardId;
    }

    public long getAccountId() {
        return accountId;
    }
}
