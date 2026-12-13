package nl.tijsbeek.services;

import nl.tijsbeek.entities.BoardStatus;
import nl.tijsbeek.entities.BoardView;
import nl.tijsbeek.entities.Task;
import nl.tijsbeek.exceptions.BoardViewNotFoundException;
import nl.tijsbeek.exceptions.InvalidTaskReferenceException;
import nl.tijsbeek.exceptions.TaskNotFoundException;
import nl.tijsbeek.interfaces.repositories.BoardStatusRepository;
import nl.tijsbeek.interfaces.repositories.TaskRepository;
import nl.tijsbeek.interfaces.services.BoardViewService;
import nl.tijsbeek.interfaces.services.FieldUpdate;
import nl.tijsbeek.interfaces.services.TaskGroupingService;
import nl.tijsbeek.interfaces.services.TaskService;
import nl.tijsbeek.results.TaskViewResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class TaskServiceImpl implements TaskService {

    private final TaskRepository taskRepository;
    private final BoardViewService boardViewService;
    private final BoardStatusRepository boardStatusRepository;
    private final TaskGroupingService taskGroupingService;
    private final BoardAccessPolicy access;

    public TaskServiceImpl(TaskRepository taskRepository, BoardViewService boardViewService,
                           BoardStatusRepository boardStatusRepository, TaskGroupingService taskGroupingService,
                           BoardAccessPolicy access) {
        this.taskRepository = taskRepository;
        this.boardViewService = boardViewService;
        this.boardStatusRepository = boardStatusRepository;
        this.taskGroupingService = taskGroupingService;
        this.access = access;
    }

    @Transactional
    @Override
    public Task createTask(long accountId, String title, Long boardId, String description, Long statusId) {
        long selectedBoardId = boardId == null ? 1L : boardId;

        access.requireEdit(accountId, selectedBoardId);

        BoardStatus status = null;
        if (statusId != null) {
            status = boardStatusRepository.findByIdAndBoardId(statusId, selectedBoardId)
                    .orElseThrow(() -> new InvalidTaskReferenceException(
                            "Status does not exist on the selected board"));
        }

        Task task = new Task(selectedBoardId, title, description, null, status);
        return taskRepository.save(task);
    }

    @Transactional
    @Override
    public void deleteTask(long accountId, long id) {
        requireEditableTask(accountId, id);
        taskRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<Task> getTask(long accountId, long id) {
        return taskRepository.findAccessibleByAccountId(id, accountId);
    }

    @Override
    public List<Task> getAllTasks(long accountId) {
        return taskRepository.findAllAccessibleByAccountId(accountId);
    }

    @Override
    public List<Task> getAllTasksByBoardId(long accountId, long boardId) {
        access.requireAccess(accountId, boardId);
        return taskRepository.findAllByBoardId(boardId);
    }

    @Override
    public TaskViewResult getTasksOfBoardView(long accountId, long boardViewId) {
        BoardView view = boardViewService.getBoardView(accountId, boardViewId)
                .orElseThrow(() -> new BoardViewNotFoundException(boardViewId));

        List<Task> tasks = taskRepository.findAllForView(view);
        List<BoardStatus> boardStatuses = boardStatusRepository.findAllByBoardId(view.getBoardId());

        return switch (view.getGroupBy()) {
            case STATUS -> taskGroupingService.groupByStatus(tasks, boardStatuses);
        };
    }

    @Transactional
    @Override
    public Task updateTask(
            long accountId,
            long taskId,
            FieldUpdate<String> title,
            FieldUpdate<String> description,
            FieldUpdate<LocalDateTime> dueDate,
            FieldUpdate<Long> statusId
    ) {
        Task task = requireEditableTask(accountId, taskId);

        if (title.supplied()) {
            task.setTitle(title.value());
        }

        if (description.supplied()) {
            task.setDescription(description.value());
        }

        if (dueDate.supplied()) {
            task.setDueDate(dueDate.value());
        }

        if (statusId.supplied()) {
            Long requestedStatusId = statusId.value();
            BoardStatus status = null;
            if (requestedStatusId != null) {
                status = boardStatusRepository.findByIdAndBoardId(requestedStatusId, task.getBoardId())
                        .orElseThrow(() -> new InvalidTaskReferenceException(
                                "Status does not exist on the selected board"));
            }

            task.setStatus(status);
        }

        return taskRepository.save(task);
    }

    private Task requireEditableTask(long accountId, long taskId) {
        Task task = taskRepository.findAccessibleByAccountId(taskId, accountId)
                .orElseThrow(() -> new TaskNotFoundException(taskId));
        access.requireEdit(accountId, task.getBoardId());
        return task;
    }
}
