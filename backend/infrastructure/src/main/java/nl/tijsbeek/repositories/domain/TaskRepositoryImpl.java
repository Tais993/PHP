package nl.tijsbeek.repositories.domain;

import nl.tijsbeek.entities.BoardStatus;
import nl.tijsbeek.entities.BoardStatusJPA;
import nl.tijsbeek.entities.BoardView;
import nl.tijsbeek.entities.Task;
import nl.tijsbeek.entities.TaskJPA;
import nl.tijsbeek.exceptions.BoardViewNotFoundException;
import nl.tijsbeek.interfaces.repositories.BoardViewRepository;
import nl.tijsbeek.interfaces.repositories.TaskRepository;
import nl.tijsbeek.mapper.BoardStatusMapper;
import nl.tijsbeek.mapper.TaskMapper;
import nl.tijsbeek.repositories.jpa.BoardStatusJpaRepository;
import nl.tijsbeek.repositories.jpa.TaskJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Repository
public class TaskRepositoryImpl implements TaskRepository {

    private final BoardViewRepository boardViewRepository;
    private final TaskJpaRepository jpaRepository;
    private final BoardStatusJpaRepository boardStatusJpaRepository;

    public TaskRepositoryImpl(BoardViewRepository boardViewRepository, TaskJpaRepository jpaRepository,
                              BoardStatusJpaRepository boardStatusJpaRepository) {
        this.boardViewRepository = boardViewRepository;
        this.jpaRepository = jpaRepository;
        this.boardStatusJpaRepository = boardStatusJpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Task> findById(long id) {
        return jpaRepository.findById(id).map(this::toDomainWithStatus);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Task> findAccessibleByAccountId(long taskId, long accountId) {
        return jpaRepository.findAccessibleByAccountId(taskId, accountId).map(this::toDomainWithStatus);
    }

    private Task toDomainWithStatus(TaskJPA task) {
        BoardStatus status = Optional.ofNullable(task.getStatusId())
                .flatMap(boardStatusJpaRepository::findById)
                .map(BoardStatusMapper::toDomain)
                .orElse(null);
        return TaskMapper.toDomain(task, status);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Task> findAll() {
        return toDomainWithStatuses(jpaRepository.findAll());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Task> findAllByBoardId(long boardId) {
        return toDomainWithStatuses(jpaRepository.findAllByBoardId(boardId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Task> findAllAccessibleByAccountId(long accountId) {
        return toDomainWithStatuses(jpaRepository.findAllAccessibleByAccountId(accountId));
    }

    private List<Task> toDomainWithStatuses(List<TaskJPA> tasks) {
        List<Long> statusIds = tasks.stream()
                .map(TaskJPA::getStatusId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, BoardStatusJPA> statuses = boardStatusJpaRepository.findAllById(statusIds).stream()
                .collect(Collectors.toMap(BoardStatusJPA::getId, Function.identity()));

        return tasks.stream()
                .map(task -> {
                    BoardStatusJPA status = statuses.get(task.getStatusId());
                    return TaskMapper.toDomain(task, status == null ? null : BoardStatusMapper.toDomain(status));
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Task> findAllForView(long boardViewId) {
        return boardViewRepository.findById(boardViewId)
                .map(this::findAllForView)
                .orElseThrow(() -> new BoardViewNotFoundException(boardViewId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Task> findAllForView(BoardView view) {
        return toDomainWithStatuses(jpaRepository.findAllForView(view));
    }

    @Override
    @Transactional
    public Task save(Task task) {
        TaskJPA saved = jpaRepository.save(TaskMapper.toJpa(task));
        return TaskMapper.toDomain(saved, task.getStatus());
    }

    @Override
    public void deleteById(long id) {
        jpaRepository.deleteById(id);
    }
}
