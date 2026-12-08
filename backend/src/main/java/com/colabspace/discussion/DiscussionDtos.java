package com.colabspace.discussion;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

public final class DiscussionDtos {

    private DiscussionDtos() {}

    public record CreateDiscussionRequest(
            @NotBlank @Size(min = 3, max = 200) String title,
            @NotBlank @Size(max = 10000) String body
    ) {}

    public record CreateCommentRequest(
            @NotBlank @Size(max = 5000) String body
    ) {}

    public record RecordConclusionRequest(
            @NotBlank @Size(min = 3, max = 5000) String conclusion
    ) {}

    public record AuthorSummary(
            Long id,
            String username,
            String displayName
    ) {}

    public record CommentResponse(
            Long id,
            Long discussionId,
            AuthorSummary author,
            String body,
            List<String> mentions,
            Instant createdAt
    ) {
        public static CommentResponse from(Comment comment) {
            List<String> mentionList = (comment.getMentions() == null || comment.getMentions().isBlank())
                    ? List.of()
                    : Arrays.stream(comment.getMentions().split(",")).filter(s -> !s.isBlank()).toList();
            return new CommentResponse(
                    comment.getId(),
                    comment.getDiscussion().getId(),
                    new AuthorSummary(
                            comment.getAuthor().getId(),
                            comment.getAuthor().getUsername(),
                            comment.getAuthor().getDisplayName()
                    ),
                    comment.getBody(),
                    mentionList,
                    comment.getCreatedAt()
            );
        }
    }

    public record DiscussionResponse(
            Long id,
            Long projectId,
            String title,
            String body,
            DiscussionStatus status,
            String conclusion,
            AuthorSummary author,
            AuthorSummary concludedBy,
            Instant concludedAt,
            long commentCount,
            List<CommentResponse> comments,
            Instant createdAt,
            Instant updatedAt
    ) {}
}
