package com.colabspace.discussion;

import com.colabspace.activity.ActivityEventType;
import com.colabspace.activity.ActivityRecorder;
import com.colabspace.common.ApiException;
import com.colabspace.discussion.DiscussionDtos.AuthorSummary;
import com.colabspace.discussion.DiscussionDtos.CommentResponse;
import com.colabspace.discussion.DiscussionDtos.CreateCommentRequest;
import com.colabspace.discussion.DiscussionDtos.CreateDiscussionRequest;
import com.colabspace.discussion.DiscussionDtos.DiscussionResponse;
import com.colabspace.discussion.DiscussionDtos.RecordConclusionRequest;
import com.colabspace.project.ProjectAccessGuard;
import com.colabspace.project.ProjectMember;
import com.colabspace.project.ProjectMemberRepository;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DiscussionService {

    private static final Pattern MENTION_PATTERN = Pattern.compile("@([a-zA-Z0-9._-]+)");

    private final DiscussionRepository discussionRepository;
    private final CommentRepository commentRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectAccessGuard accessGuard;
    private final ActivityRecorder activityRecorder;

    public DiscussionService(DiscussionRepository discussionRepository,
                             CommentRepository commentRepository,
                             ProjectMemberRepository memberRepository,
                             ProjectAccessGuard accessGuard,
                             ActivityRecorder activityRecorder) {
        this.discussionRepository = discussionRepository;
        this.commentRepository = commentRepository;
        this.memberRepository = memberRepository;
        this.accessGuard = accessGuard;
        this.activityRecorder = activityRecorder;
    }

    @Transactional(readOnly = true)
    public List<DiscussionResponse> listDiscussions(Long projectId, Long userId) {
        accessGuard.requireMembership(projectId, userId);
        return discussionRepository.findAllByProjectIdWithAuthor(projectId).stream()
                .map(d -> toResponse(d, List.of(), commentRepository.countByDiscussionId(d.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public DiscussionResponse getDiscussion(Long projectId, Long discussionId, Long userId) {
        accessGuard.requireMembership(projectId, userId);
        Discussion discussion = discussionRepository.findByIdAndProjectIdWithAuthor(discussionId, projectId)
                .orElseThrow(() -> ApiException.notFound("Discussion not found"));
        List<CommentResponse> comments = commentRepository.findAllByDiscussionIdWithAuthor(discussionId).stream()
                .map(CommentResponse::from)
                .toList();
        return toResponse(discussion, comments, comments.size());
    }

    @Transactional
    public DiscussionResponse createDiscussion(Long projectId, CreateDiscussionRequest request, Long userId) {
        ProjectMember member = accessGuard.requireMembership(projectId, userId);

        Discussion discussion = new Discussion();
        discussion.setProject(member.getProject());
        discussion.setAuthor(member.getUser());
        discussion.setTitle(request.title().trim());
        discussion.setBody(request.body().trim());
        discussion.setStatus(DiscussionStatus.OPEN);

        Discussion saved = discussionRepository.save(discussion);
        activityRecorder.record(
                projectId,
                member.getUser(),
                ActivityEventType.DISCUSSION_CREATED,
                "DISCUSSION",
                saved.getId(),
                "Started discussion \"" + saved.getTitle() + "\"",
                Map.of()
        );
        return toResponse(saved, List.of(), 0);
    }

    @Transactional
    public CommentResponse addComment(Long projectId, Long discussionId, CreateCommentRequest request, Long userId) {
        ProjectMember member = accessGuard.requireMembership(projectId, userId);
        Discussion discussion = discussionRepository.findByIdAndProjectIdWithAuthor(discussionId, projectId)
                .orElseThrow(() -> ApiException.notFound("Discussion not found"));

        Set<String> validMemberHandles = memberRepository.findAllByProjectIdWithUser(projectId).stream()
                .map(pm -> pm.getUser().getUsername().toLowerCase())
                .collect(Collectors.toSet());

        Set<String> mentionedHandles = extractMentions(request.body(), validMemberHandles);

        Comment comment = new Comment();
        comment.setDiscussion(discussion);
        comment.setAuthor(member.getUser());
        comment.setBody(request.body().trim());
        comment.setMentions(String.join(",", mentionedHandles));

        Comment saved = commentRepository.save(comment);
        discussion.setUpdatedAt(Instant.now());
        discussionRepository.save(discussion);

        activityRecorder.record(
                projectId,
                member.getUser(),
                ActivityEventType.COMMENT_ADDED,
                "DISCUSSION",
                discussion.getId(),
                "Replied on \"" + discussion.getTitle() + "\"",
                mentionedHandles.isEmpty() ? Map.of() : Map.of("mentions", mentionedHandles)
        );
        return CommentResponse.from(saved);
    }

    @Transactional
    public DiscussionResponse recordConclusion(Long projectId, Long discussionId, RecordConclusionRequest request, Long userId) {
        ProjectMember member = accessGuard.requireMembership(projectId, userId);
        Discussion discussion = discussionRepository.findByIdAndProjectIdWithAuthor(discussionId, projectId)
                .orElseThrow(() -> ApiException.notFound("Discussion not found"));

        discussion.setConclusion(request.conclusion().trim());
        discussion.setStatus(DiscussionStatus.RESOLVED);
        discussion.setConcludedBy(member.getUser());
        discussion.setConcludedAt(Instant.now());

        Discussion saved = discussionRepository.save(discussion);
        activityRecorder.record(
                projectId,
                member.getUser(),
                ActivityEventType.DISCUSSION_CONCLUDED,
                "DISCUSSION",
                saved.getId(),
                "Recorded conclusion for \"" + saved.getTitle() + "\"",
                Map.of("status", saved.getStatus().name())
        );

        List<CommentResponse> comments = commentRepository.findAllByDiscussionIdWithAuthor(discussionId).stream()
                .map(CommentResponse::from)
                .toList();
        return toResponse(saved, comments, comments.size());
    }

    @Transactional
    public DiscussionResponse reopenDiscussion(Long projectId, Long discussionId, Long userId) {
        accessGuard.requireMembership(projectId, userId);
        Discussion discussion = discussionRepository.findByIdAndProjectIdWithAuthor(discussionId, projectId)
                .orElseThrow(() -> ApiException.notFound("Discussion not found"));

        discussion.setStatus(DiscussionStatus.OPEN);
        Discussion saved = discussionRepository.save(discussion);
        List<CommentResponse> comments = commentRepository.findAllByDiscussionIdWithAuthor(discussionId).stream()
                .map(CommentResponse::from)
                .toList();
        return toResponse(saved, comments, comments.size());
    }

    private Set<String> extractMentions(String body, Set<String> validHandles) {
        Set<String> found = new LinkedHashSet<>();
        Matcher matcher = MENTION_PATTERN.matcher(body);
        while (matcher.find()) {
            String handle = matcher.group(1).toLowerCase();
            if (validHandles.contains(handle)) {
                found.add(handle);
            }
        }
        return found;
    }

    private DiscussionResponse toResponse(Discussion d, List<CommentResponse> comments, long commentCount) {
        AuthorSummary author = new AuthorSummary(
                d.getAuthor().getId(),
                d.getAuthor().getUsername(),
                d.getAuthor().getDisplayName()
        );
        AuthorSummary concludedBy = d.getConcludedBy() == null ? null : new AuthorSummary(
                d.getConcludedBy().getId(),
                d.getConcludedBy().getUsername(),
                d.getConcludedBy().getDisplayName()
        );
        return new DiscussionResponse(
                d.getId(),
                d.getProject().getId(),
                d.getTitle(),
                d.getBody(),
                d.getStatus(),
                d.getConclusion(),
                author,
                concludedBy,
                d.getConcludedAt(),
                commentCount,
                comments,
                d.getCreatedAt(),
                d.getUpdatedAt()
        );
    }
}
