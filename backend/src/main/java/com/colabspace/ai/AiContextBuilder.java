package com.colabspace.ai;

import com.colabspace.activity.ActivityEvent;
import com.colabspace.activity.ActivityEventRepository;
import com.colabspace.discussion.Comment;
import com.colabspace.discussion.CommentRepository;
import com.colabspace.discussion.Discussion;
import com.colabspace.discussion.DiscussionRepository;
import com.colabspace.project.Project;
import com.colabspace.project.ProjectMember;
import com.colabspace.project.ProjectMemberRepository;
import com.colabspace.task.Task;
import com.colabspace.task.TaskRepository;
import com.colabspace.task.TaskStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/**
 * Read-only context assembler scoped strictly to an authorized project.
 * Excludes credentials, password hashes, and webhook secrets.
 */
@Component
public class AiContextBuilder {

    private final ProjectMemberRepository memberRepository;
    private final DiscussionRepository discussionRepository;
    private final CommentRepository commentRepository;
    private final TaskRepository taskRepository;
    private final ActivityEventRepository activityRepository;

    public AiContextBuilder(ProjectMemberRepository memberRepository,
                            DiscussionRepository discussionRepository,
                            CommentRepository commentRepository,
                            TaskRepository taskRepository,
                            ActivityEventRepository activityRepository) {
        this.memberRepository = memberRepository;
        this.discussionRepository = discussionRepository;
        this.commentRepository = commentRepository;
        this.taskRepository = taskRepository;
        this.activityRepository = activityRepository;
    }

    public ProjectContextSnapshot buildSnapshot(Project project, AiAnalysisType analysisType, String focusQuestion) {
        List<ProjectMember> members = memberRepository.findAllByProjectIdWithUser(project.getId());
        List<Discussion> discussions = discussionRepository.findAllByProjectIdWithAuthor(project.getId());
        List<Task> tasks = taskRepository.findAllByProjectIdWithUsers(project.getId());
        List<ActivityEvent> recentActivity = activityRepository
                .findByProjectIdOrderByCreatedAtDescIdDesc(project.getId(), PageRequest.of(0, 20));

        List<DiscussionContext> discussionContexts = discussions.stream()
                .limit(20)
                .map(d -> {
                    List<Comment> comments = commentRepository.findAllByDiscussionIdWithAuthor(d.getId());
                    List<String> recentReplies = comments.stream()
                            .skip(Math.max(0, comments.size() - 5))
                            .map(c -> "@" + c.getAuthor().getUsername() + ": " + truncate(c.getBody(), 240))
                            .toList();
                    return new DiscussionContext(
                            d.getId(),
                            d.getTitle(),
                            d.getStatus().name(),
                            d.getConclusion(),
                            comments.size(),
                            recentReplies
                    );
                })
                .toList();

        Instant now = Instant.now();
        List<TaskContext> taskContexts = tasks.stream()
                .limit(35)
                .map(t -> new TaskContext(
                        t.getId(),
                        t.getTitle(),
                        t.getStatus().name(),
                        t.getPriority().name(),
                        t.getAssignee() != null ? t.getAssignee().getUsername() : null,
                        t.getDueDate(),
                        t.getStatus() != TaskStatus.DONE && t.getDueDate() != null && t.getDueDate().isBefore(now)
                ))
                .toList();

        List<ActivityContext> activityContexts = recentActivity.stream()
                .map(a -> new ActivityContext(a.getId(), a.getEventType().name(), a.getActorLabel(), a.getSummary(), a.getCreatedAt()))
                .toList();

        List<String> memberHandles = members.stream()
                .map(m -> m.getUser().getUsername() + " (" + m.getRole().name() + ")")
                .toList();

        return new ProjectContextSnapshot(
                project.getId(),
                project.getName(),
                project.getDescription(),
                analysisType,
                focusQuestion,
                memberHandles,
                discussionContexts,
                taskContexts,
                activityContexts
        );
    }

    private String truncate(String text, int max) {
        if (text == null || text.length() <= max) {
            return text;
        }
        return text.substring(0, max) + "...";
    }

    public record DiscussionContext(
            Long id,
            String title,
            String status,
            String conclusion,
            int commentCount,
            List<String> recentReplies
    ) {}

    public record TaskContext(
            Long id,
            String title,
            String status,
            String priority,
            String assigneeUsername,
            Instant dueDate,
            boolean overdue
    ) {}

    public record ActivityContext(
            Long id,
            String eventType,
            String actorLabel,
            String summary,
            Instant createdAt
    ) {}

    public record ProjectContextSnapshot(
            Long projectId,
            String projectName,
            String projectDescription,
            AiAnalysisType analysisType,
            String focusQuestion,
            List<String> members,
            List<DiscussionContext> discussions,
            List<TaskContext> tasks,
            List<ActivityContext> recentActivity
    ) {}
}
