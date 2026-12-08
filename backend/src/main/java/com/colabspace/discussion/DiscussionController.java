package com.colabspace.discussion;

import com.colabspace.auth.UserPrincipal;
import com.colabspace.discussion.DiscussionDtos.CommentResponse;
import com.colabspace.discussion.DiscussionDtos.CreateCommentRequest;
import com.colabspace.discussion.DiscussionDtos.CreateDiscussionRequest;
import com.colabspace.discussion.DiscussionDtos.DiscussionResponse;
import com.colabspace.discussion.DiscussionDtos.RecordConclusionRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/discussions")
public class DiscussionController {

    private final DiscussionService discussionService;

    public DiscussionController(DiscussionService discussionService) {
        this.discussionService = discussionService;
    }

    @GetMapping
    public List<DiscussionResponse> list(@PathVariable Long projectId,
                                         @AuthenticationPrincipal UserPrincipal principal) {
        return discussionService.listDiscussions(projectId, principal.getId());
    }

    @PostMapping
    public ResponseEntity<DiscussionResponse> create(@PathVariable Long projectId,
                                                     @Valid @RequestBody CreateDiscussionRequest request,
                                                     @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(discussionService.createDiscussion(projectId, request, principal.getId()));
    }

    @GetMapping("/{discussionId}")
    public DiscussionResponse get(@PathVariable Long projectId,
                                  @PathVariable Long discussionId,
                                  @AuthenticationPrincipal UserPrincipal principal) {
        return discussionService.getDiscussion(projectId, discussionId, principal.getId());
    }

    @PostMapping("/{discussionId}/comments")
    public ResponseEntity<CommentResponse> addComment(@PathVariable Long projectId,
                                                      @PathVariable Long discussionId,
                                                      @Valid @RequestBody CreateCommentRequest request,
                                                      @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(discussionService.addComment(projectId, discussionId, request, principal.getId()));
    }

    @PatchMapping("/{discussionId}/conclusion")
    public DiscussionResponse recordConclusion(@PathVariable Long projectId,
                                               @PathVariable Long discussionId,
                                               @Valid @RequestBody RecordConclusionRequest request,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        return discussionService.recordConclusion(projectId, discussionId, request, principal.getId());
    }

    @PatchMapping("/{discussionId}/reopen")
    public DiscussionResponse reopen(@PathVariable Long projectId,
                                     @PathVariable Long discussionId,
                                     @AuthenticationPrincipal UserPrincipal principal) {
        return discussionService.reopenDiscussion(projectId, discussionId, principal.getId());
    }
}
