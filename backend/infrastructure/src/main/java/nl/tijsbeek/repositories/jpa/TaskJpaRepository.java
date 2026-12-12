package nl.tijsbeek.repositories.jpa;

import nl.tijsbeek.entities.TaskJPA;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TaskJpaRepository
        extends JpaRepository<TaskJPA, Long>, TaskViewQueries {

    List<TaskJPA> findAllByBoardId(long boardId);

    @Query("""
            SELECT task FROM TaskJPA task JOIN task.board board
            WHERE
            """ + BoardJpaRepository.ACCESSIBLE_TO_ACCOUNT)
    List<TaskJPA> findAllAccessibleByAccountId(@Param("accountId") long accountId);

    @Query("""
            SELECT task FROM TaskJPA task JOIN task.board board
            WHERE task.id = :taskId AND (
            """ + BoardJpaRepository.ACCESSIBLE_TO_ACCOUNT + ")")
    Optional<TaskJPA> findAccessibleByAccountId(@Param("taskId") long taskId, @Param("accountId") long accountId);
}
