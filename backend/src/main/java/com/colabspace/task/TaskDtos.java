package com.colabspace.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class TaskDtos {

    private TaskDtos() {}

    public record CreateTaskRequest(
            @NotBlank @Size(min = 2, max = 200) String title,
            @Size(max = 5000) String description,
            TaskPriority priority,
            Long assigneeId,
            Instant dueDate
    ) {}

    public record UpdateTaskRequest(
            @Size(min = 2, max = 200) String title,
            @Size(max = 5000) String description,
            TaskStatus status,
            TaskPriority priority,
            Long assigneeId,
            Boolean clearAssignee,
            Instant dueDate
    ) {}

    public record UserRef(
            Long id,
            String username,
            String displayName
    ) {}

    public record TaskResponse(
            Long id,
            Long projectId,
            String title,
            String description,
            TaskStatus status,
            TaskPriority priority,
            UserRef assignee,
            UserRef createdBy,
            Instant dueDate,
            boolean overdue,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static TaskResponse from(Task task) {
            Instant now = Instant.now();
            boolean isOverdue = task.getStatus() != TaskStatus.DONE
                    && task.getDueDate() != null
                    && task.getDueDate().isBefore(now);
            UserRef assigneeRef = task.getAssignee() == null ? null : new UserRef(
                    task.getAssignee().getId(),
                    task.getAssignee().getUsername(),
                    task.getAssignee().getDisplayName()
            );
            UserRef creatorRef = new UserRef(
                    task.getCreatedBy().getId(),
                    task.getCreatedBy().getUsername(),
                    task.getCreatedBy().getDisplayName()
            );
            return new TaskResponse(
                    task.getId(),
                    task.getProject().getId(),
                    task.getTitle(),
                    task.getDescription(),
                    task.getStatus(),
                    task.getPriority(),
                    assigneeRef,
                    creatorRef,
                    task.getDueDate(),
                    isOverdue,
                    task.getCreatedAt(),
                    task.getUpdatedAt()
            );
        }
    }
}
