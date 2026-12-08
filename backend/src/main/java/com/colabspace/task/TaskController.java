package com.colabspace.task;

import com.colabspace.auth.UserPrincipal;
import com.colabspace.task.TaskDtos.CreateTaskRequest;
import com.colabspace.task.TaskDtos.TaskResponse;
import com.colabspace.task.TaskDtos.UpdateTaskRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    public List<TaskResponse> list(@PathVariable Long projectId,
                                   @AuthenticationPrincipal UserPrincipal principal) {
        return taskService.listTasks(projectId, principal.getId());
    }

    @PostMapping
    public ResponseEntity<TaskResponse> create(@PathVariable Long projectId,
                                               @Valid @RequestBody CreateTaskRequest request,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskService.createTask(projectId, request, principal.getId()));
    }

    @PatchMapping("/{taskId}")
    public TaskResponse update(@PathVariable Long projectId,
                               @PathVariable Long taskId,
                               @Valid @RequestBody UpdateTaskRequest request,
                               @AuthenticationPrincipal UserPrincipal principal) {
        return taskService.updateTask(projectId, taskId, request, principal.getId());
    }

    @DeleteMapping("/{taskId}")
    public ResponseEntity<Void> delete(@PathVariable Long projectId,
                                       @PathVariable Long taskId,
                                       @AuthenticationPrincipal UserPrincipal principal) {
        taskService.deleteTask(projectId, taskId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
