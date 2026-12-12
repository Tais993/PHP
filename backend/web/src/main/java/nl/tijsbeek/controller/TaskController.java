package nl.tijsbeek.controller;

import nl.tijsbeek.dto.request.CreateTaskRequest;
import nl.tijsbeek.dto.request.UpdateTaskRequest;
import nl.tijsbeek.dto.response.TaskResponse;
import nl.tijsbeek.exceptions.TaskNotFoundException;
import nl.tijsbeek.interfaces.services.TaskService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static java.util.Objects.requireNonNull;

@RestController
@RequestMapping("/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = requireNonNull(taskService);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@AuthenticationPrincipal Long accountId, @RequestBody CreateTaskRequest request) {
        // TODO make this use a domain object instead?
        return TaskResponse.fromDomain(taskService.createTask(
                accountId, request.title(), request.boardId(), request.description(), request.statusId()));
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<TaskResponse> receive(@AuthenticationPrincipal Long accountId) {
        return taskService.getAllTasks(accountId)
                .stream()
                .map(TaskResponse::fromDomain)
                .toList();
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public TaskResponse receive(@AuthenticationPrincipal Long accountId, @PathVariable long id) {
        return taskService.getTask(accountId, id)
                .map(TaskResponse::fromDomain)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public TaskResponse update(@AuthenticationPrincipal Long accountId, @PathVariable long id,
                               @RequestBody UpdateTaskRequest request) {
        return TaskResponse.fromDomain(taskService.updateTask(accountId, id, request.titleToFieldUpdate(),
                request.descriptionToFieldUpdate(), request.dueDateToFieldUpdate(), request.statusToFieldUpdate()));
    }


    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long accountId, @PathVariable long id) {
        taskService.deleteTask(accountId, id);
    }
}
