package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.BoardMembershipJPA;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BoardMembershipJpaRepository extends JpaRepository<BoardMembershipJPA, BoardMembershipJPA.Key> {

    List<BoardMembershipJPA> findAllByBoardIdOrderByAccountId(long boardId);
}
