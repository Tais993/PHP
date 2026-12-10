package nl.tijsbeek.entities;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

import static nl.tijsbeek.entities.Task.MAX_TITLE_LENGTH;

@Entity
@Table(name = "board")
public class BoardJPA {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_account_id")
    private Long ownerAccountId;

    @Column(name = "title", nullable = false, length = MAX_TITLE_LENGTH)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "text")
    private String description;

    @OneToMany(mappedBy = "board", cascade = {CascadeType.PERSIST, CascadeType.MERGE,
            CascadeType.REFRESH, CascadeType.DETACH})
    @OrderBy("position ASC, id ASC")
    private List<BoardStatusJPA> statuses = new ArrayList<>();

    public BoardJPA() {
        // Required by JPA
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getOwnerAccountId() {
        return ownerAccountId;
    }

    public void setOwnerAccountId(Long ownerAccountId) {
        this.ownerAccountId = ownerAccountId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public List<BoardStatusJPA> getStatuses() {
        return statuses;
    }

    public void addStatus(BoardStatusJPA status) {
        status.setBoard(this);
        statuses.add(status);
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
