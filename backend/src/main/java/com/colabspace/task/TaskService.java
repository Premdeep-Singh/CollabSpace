package com.colabspace.task;

import com.colabspace.activity.ActivityEventType;
import com.colabspace.activity.ActivityRecorder;
import com.colabspace.auth.User;
import com.colabspace.common.ApiException;
import com.colabspace.project.ProjectAccessGuard;
import com.colabspace.project.ProjectMember;
import com.colabspace.project.ProjectMemberRepository;
import com.colabspace.project.ProjectRole;
import com.colabspace.task.TaskDtos.CreateTaskRequest;
import com.colabspace.task.TaskDtos.TaskResponse;
import com.colabspace.task.TaskDtos.UpdateTaskRequest;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectAccessGuard accessGuard;
    private final ActivityRecorder activityRecorder;

    public TaskService(TaskRepository taskRepository,
                       ProjectMemberRepository memberRepository,
                       ProjectAccessGuard accessGuard,
                       ActivityRecorder activityRecorder) {
        this.taskRepository = taskRepository;
        this.memberRepository = memberRepository;
        this.accessGuard = accessGuard;
        this.activityRecorder = activityRecorder;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> listTasks(Long projectId, Long userId) {
        accessGuard.requireMembership(projectId, userId);
        return taskRepository.findAllByProjectIdWithUsers(projectId).stream()
                .map(TaskResponse::from)
                .toList();
    }

    @Transactional
    public TaskResponse createTask(Long projectId, CreateTaskRequest request, Long userId) {
        ProjectMember actor = accessGuard.requireMembership(projectId, userId);

        User assignee = null;
        if (request.assigneeId() != null) {
            if (actor.getRole() != ProjectRole.ADMIN) {
                throw ApiException.forbidden("Only Project Admins can assign tasks");
            }
            assignee = resolveProjectMemberUser(projectId, request.assigneeId());
        }

        Task task = new Task();
        task.setProject(actor.getProject());
        task.setTitle(request.title().trim());
        task.setDescription(request.description() != null ? request.description().trim() : null);
        task.setPriority(request.priority() != null ? request.priority() : TaskPriority.MEDIUM);
        task.setStatus(TaskStatus.TODO);
        task.setAssignee(assignee);
        task.setCreatedBy(actor.getUser());
        task.setDueDate(request.dueDate());

        Task saved = taskRepository.save(task);
        activityRecorder.record(
                projectId,
                actor.getUser(),
                ActivityEventType.TASK_CREATED,
                "TASK",
                saved.getId(),
                "Created task \"" + saved.getTitle() + "\""
                        + (assignee != null ? " (assigned to @" + assignee.getUsername() + ")" : ""),
                Map.of("priority", saved.getPriority().name())
        );

        return TaskResponse.from(saved);
    }

    @Transactional
    public TaskResponse updateTask(Long projectId, Long taskId, UpdateTaskRequest request, Long userId) {
        ProjectMember actor = accessGuard.requireMembership(projectId, userId);
        Task task = taskRepository.findByIdAndProjectIdWithUsers(taskId, projectId)
                .orElseThrow(() -> ApiException.notFound("Task not found"));

        boolean isAdmin = actor.getRole() == ProjectRole.ADMIN;
        boolean isAssignee = task.getAssignee() != null && Objects.equals(task.getAssignee().getId(), userId);

        if (!isAdmin) {
            if (request.assigneeId() != null || Boolean.TRUE.equals(request.clearAssignee())) {
                throw ApiException.forbidden("Only Project Admins can assign or reassign tasks");
            }
            boolean nonStatusEdit = request.title() != null || request.description() != null
                    || request.priority() != null || request.dueDate() != null;
            if (nonStatusEdit) {
                throw ApiException.forbidden("Only Project Admins can edit task details");
            }
            if (!isAssignee) {
                throw ApiException.forbidden("Members can only update status on tasks assigned to them");
            }
        }

        TaskStatus previousStatus = task.getStatus();
        User previousAssignee = task.getAssignee();

        if (request.title() != null && !request.title().isBlank()) {
            task.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            task.setDescription(request.description().trim());
        }
        if (request.priority() != null) {
            task.setPriority(request.priority());
        }
        if (request.dueDate() != null) {
            task.setDueDate(request.dueDate());
        }
        if (Boolean.TRUE.equals(request.clearAssignee())) {
            task.setAssignee(null);
        } else if (request.assigneeId() != null) {
            task.setAssignee(resolveProjectMemberUser(projectId, request.assigneeId()));
        }
        if (request.status() != null) {
            task.setStatus(request.status());
        }

        Task saved = taskRepository.save(task);
        recordTaskUpdates(projectId, actor.getUser(), saved, previousStatus, previousAssignee);

        return TaskResponse.from(saved);
    }

    @Transactional
    public void deleteTask(Long projectId, Long taskId, Long userId) {
        accessGuard.requireAdmin(projectId, userId);
        Task task = taskRepository.findByIdAndProjectIdWithUsers(taskId, projectId)
                .orElseThrow(() -> ApiException.notFound("Task not found"));
        taskRepository.delete(task);
    }

    private User resolveProjectMemberUser(Long projectId, Long memberUserId) {
        return memberRepository.findMembership(projectId, memberUserId)
                .map(ProjectMember::getUser)
                .orElseThrow(() -> ApiException.badRequest("Assignee must be a member of the project"));
    }

    private void recordTaskUpdates(Long projectId,
                                   User actor,
                                   Task saved,
                                   TaskStatus previousStatus,
                                   User previousAssignee) {
        Long prevAssigneeId = previousAssignee != null ? previousAssignee.getId() : null;
        Long nextAssigneeId = saved.getAssignee() != null ? saved.getAssignee().getId() : null;

        if (!Objects.equals(prevAssigneeId, nextAssigneeId)) {
            String targetName = saved.getAssignee() != null
                    ? "@" + saved.getAssignee().getUsername()
                    : "unassigned";
            activityRecorder.record(
                    projectId,
                    actor,
                    ActivityEventType.TASK_ASSIGNED,
                    "TASK",
                    saved.getId(),
                    "Assigned task \"" + saved.getTitle() + "\" to " + targetName,
                    Map.of("assignee", targetName)
            );
        }

        if (previousStatus != saved.getStatus()) {
            activityRecorder.record(
                    projectId,
                    actor,
                    ActivityEventType.TASK_STATUS_CHANGED,
                    "TASK",
                    saved.getId(),
                    "Moved task \"" + saved.getTitle() + "\" from " + previousStatus + " to " + saved.getStatus(),
                    Map.of("from", previousStatus.name(), "to", saved.getStatus().name())
            );
        }
    }
}
