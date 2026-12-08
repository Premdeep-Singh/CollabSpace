package com.colabspace.activity;

import com.colabspace.activity.ActivityDtos.ActivityEventResponse;
import com.colabspace.activity.ActivityDtos.ProjectDashboardResponse;
import com.colabspace.discussion.DiscussionRepository;
import com.colabspace.discussion.DiscussionStatus;
import com.colabspace.project.ProjectAccessGuard;
import com.colabspace.task.TaskRepository;
import com.colabspace.task.TaskStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityService {

    private final ActivityEventRepository activityRepository;
    private final DiscussionRepository discussionRepository;
    private final TaskRepository taskRepository;
    private final ProjectAccessGuard accessGuard;

    public ActivityService(ActivityEventRepository activityRepository,
                           DiscussionRepository discussionRepository,
                           TaskRepository taskRepository,
                           ProjectAccessGuard accessGuard) {
        this.activityRepository = activityRepository;
        this.discussionRepository = discussionRepository;
        this.taskRepository = taskRepository;
        this.accessGuard = accessGuard;
    }

    @Transactional(readOnly = true)
    public List<ActivityEventResponse> listActivity(Long projectId, int limit, Long userId) {
        accessGuard.requireMembership(projectId, userId);
        int bounded = Math.max(1, Math.min(limit, 100));
        return activityRepository.findByProjectIdOrderByCreatedAtDescIdDesc(projectId, PageRequest.of(0, bounded))
                .stream()
                .map(ActivityEventResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectDashboardResponse getDashboard(Long projectId, Long userId) {
        accessGuard.requireMembership(projectId, userId);

        long openDiscussions = discussionRepository.countByProjectIdAndStatus(projectId, DiscussionStatus.OPEN);
        long resolvedDiscussions = discussionRepository.countByProjectIdAndStatus(projectId, DiscussionStatus.RESOLVED);

        long todoTasks = taskRepository.countByProjectIdAndStatus(projectId, TaskStatus.TODO);
        long inProgressTasks = taskRepository.countByProjectIdAndStatus(projectId, TaskStatus.IN_PROGRESS);
        long blockedTasks = taskRepository.countByProjectIdAndStatus(projectId, TaskStatus.BLOCKED);
        long doneTasks = taskRepository.countByProjectIdAndStatus(projectId, TaskStatus.DONE);
        long overdueTasks = taskRepository.countOverdueByProjectId(projectId, Instant.now());

        long totalActivity = activityRepository.countByProjectId(projectId);
        List<ActivityEventResponse> recent = activityRepository
                .findByProjectIdOrderByCreatedAtDescIdDesc(projectId, PageRequest.of(0, 12))
                .stream()
                .map(ActivityEventResponse::from)
                .toList();

        return new ProjectDashboardResponse(
                projectId,
                openDiscussions,
                resolvedDiscussions,
                todoTasks,
                inProgressTasks,
                blockedTasks,
                doneTasks,
                overdueTasks,
                totalActivity,
                recent
        );
    }
}
