package com.colabspace.common;

import com.colabspace.activity.ActivityEventType;
import com.colabspace.activity.ActivityRecorder;
import com.colabspace.auth.User;
import com.colabspace.auth.UserRepository;
import com.colabspace.discussion.Comment;
import com.colabspace.discussion.CommentRepository;
import com.colabspace.discussion.Discussion;
import com.colabspace.discussion.DiscussionRepository;
import com.colabspace.discussion.DiscussionStatus;
import com.colabspace.project.Project;
import com.colabspace.project.ProjectMember;
import com.colabspace.project.ProjectMemberRepository;
import com.colabspace.project.ProjectRepository;
import com.colabspace.project.ProjectRole;
import com.colabspace.repository.RepositoryLink;
import com.colabspace.repository.RepositoryLinkRepository;
import com.colabspace.task.Task;
import com.colabspace.task.TaskPriority;
import com.colabspace.task.TaskRepository;
import com.colabspace.task.TaskStatus;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(prefix = "colabspace.seed", name = "enabled", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final DiscussionRepository discussionRepository;
    private final CommentRepository commentRepository;
    private final TaskRepository taskRepository;
    private final RepositoryLinkRepository repoLinkRepository;
    private final ActivityRecorder activityRecorder;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(UserRepository userRepository,
                          ProjectRepository projectRepository,
                          ProjectMemberRepository memberRepository,
                          DiscussionRepository discussionRepository,
                          CommentRepository commentRepository,
                          TaskRepository taskRepository,
                          RepositoryLinkRepository repoLinkRepository,
                          ActivityRecorder activityRecorder,
                          PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.projectRepository = projectRepository;
        this.memberRepository = memberRepository;
        this.discussionRepository = discussionRepository;
        this.commentRepository = commentRepository;
        this.taskRepository = taskRepository;
        this.repoLinkRepository = repoLinkRepository;
        this.activityRecorder = activityRecorder;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        User alice = createUser("alice@colabspace.dev", "alice", "Alice Chen", "password123");
        User bob = createUser("bob@colabspace.dev", "bob", "Bob Rivera", "password123");

        Project project = new Project();
        project.setName("ColabSpace Core PoC");
        project.setDescription("Baseline v0.1 collaboration platform with project isolation, Admin-assigned tasks, HMAC webhooks, and assistive AI.");
        project.setAiEnabled(true);
        project.setCreatedBy(alice);
        project = projectRepository.save(project);

        addMember(project, alice, ProjectRole.ADMIN);
        addMember(project, bob, ProjectRole.MEMBER);

        Discussion d1 = new Discussion();
        d1.setProject(project);
        d1.setAuthor(alice);
        d1.setTitle("Database migration strategy for PoC");
        d1.setBody("Should we standardize on Flyway SQL migrations for both PostgreSQL and local H2 testing?");
        d1.setStatus(DiscussionStatus.RESOLVED);
        d1.setConclusion("Use Flyway SQL migrations compatible with PostgreSQL 16 and H2 PostgreSQL mode.");
        d1.setConcludedBy(alice);
        d1.setConcludedAt(Instant.now().minus(1, ChronoUnit.DAYS));
        d1 = discussionRepository.save(d1);

        Comment c1 = new Comment();
        c1.setDiscussion(d1);
        c1.setAuthor(bob);
        c1.setBody("@alice Agreed — keeping V1/V2 standard SQL avoids drift between CI and Docker Compose.");
        c1.setMentions("alice");
        commentRepository.save(c1);

        Discussion d2 = new Discussion();
        d2.setProject(project);
        d2.setAuthor(bob);
        d2.setTitle("AI provider rollout & rate-limit safeguards");
        d2.setBody("Let's finalize timeout defaults and structured output validation before enabling live keys in staging.");
        d2.setStatus(DiscussionStatus.OPEN);
        d2 = discussionRepository.save(d2);

        Comment c2 = new Comment();
        c2.setDiscussion(d2);
        c2.setAuthor(alice);
        c2.setBody("@bob Let's keep explicit project + user consent checks mandatory and fall back cleanly offline.");
        c2.setMentions("bob");
        commentRepository.save(c2);

        createTask(project, "Finalize HMAC-SHA256 webhook verification",
                "Ensure constant-time signature validation on /api/webhooks/github/{projectId}.",
                TaskStatus.DONE, TaskPriority.HIGH, alice, alice, Instant.now().minus(2, ChronoUnit.DAYS));
        createTask(project, "Implement project catch-up AI summary UI",
                "Display structured highlights, risks, and clickable entity references.",
                TaskStatus.IN_PROGRESS, TaskPriority.HIGH, bob, alice, Instant.now().plus(2, ChronoUnit.DAYS));
        createTask(project, "Verify Docker Compose PostgreSQL healthcheck",
                "Overdue staging readiness task awaiting container verification.",
                TaskStatus.TODO, TaskPriority.URGENT, bob, alice, Instant.now().minus(1, ChronoUnit.DAYS));
        createTask(project, "Confirm staging OpenAI-compatible API key",
                "Blocked until team selects final provider credentials.",
                TaskStatus.BLOCKED, TaskPriority.MEDIUM, null, alice, Instant.now().plus(4, ChronoUnit.DAYS));

        RepositoryLink link = new RepositoryLink();
        link.setProject(project);
        link.setRepoOwner("colabspace");
        link.setRepoName("colabspace-poc");
        link.setRepoUrl("https://github.com/colabspace/colabspace-poc");
        link.setWebhookSecret("colabspace-demo-webhook-secret");
        link.setCreatedBy(alice);
        repoLinkRepository.save(link);

        activityRecorder.record(project.getId(), alice, ActivityEventType.PROJECT_CREATED,
                "PROJECT", project.getId(), "Created project \"" + project.getName() + "\"", Map.of());
        activityRecorder.record(project.getId(), alice, ActivityEventType.DISCUSSION_CONCLUDED,
                "DISCUSSION", d1.getId(), "Recorded conclusion for \"" + d1.getTitle() + "\"", Map.of());
        activityRecorder.recordExternal(project.getId(), "GitHub: alice", ActivityEventType.GITHUB_PUSH,
                "REPOSITORY", link.getId(), "[colabspace/colabspace-poc] Push to main (2 commit(s)): feat: initial PoC scaffold",
                Map.of("branch", "main"));
    }

    private User createUser(String email, String username, String displayName, String password) {
        User u = new User();
        u.setEmail(email);
        u.setUsername(username);
        u.setDisplayName(displayName);
        u.setPasswordHash(passwordEncoder.encode(password));
        return userRepository.save(u);
    }

    private void addMember(Project project, User user, ProjectRole role) {
        ProjectMember pm = new ProjectMember();
        pm.setProject(project);
        pm.setUser(user);
        pm.setRole(role);
        memberRepository.save(pm);
    }

    private void createTask(Project project,
                            String title,
                            String description,
                            TaskStatus status,
                            TaskPriority priority,
                            User assignee,
                            User creator,
                            Instant dueDate) {
        Task task = new Task();
        task.setProject(project);
        task.setTitle(title);
        task.setDescription(description);
        task.setStatus(status);
        task.setPriority(priority);
        task.setAssignee(assignee);
        task.setCreatedBy(creator);
        task.setDueDate(dueDate);
        taskRepository.save(task);
    }
}
