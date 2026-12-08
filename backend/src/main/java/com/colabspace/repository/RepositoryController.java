package com.colabspace.repository;

import com.colabspace.auth.UserPrincipal;
import com.colabspace.repository.RepositoryDtos.CreateRepositoryLinkRequest;
import com.colabspace.repository.RepositoryDtos.RepositoryLinkResponse;
import com.colabspace.repository.RepositoryDtos.SimulateWebhookRequest;
import com.colabspace.repository.RepositoryDtos.WebhookIngestResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/repositories")
public class RepositoryController {

    private final GitHubWebhookService webhookService;

    public RepositoryController(GitHubWebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @GetMapping
    public List<RepositoryLinkResponse> list(@PathVariable Long projectId,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        return webhookService.listLinks(projectId, principal.getId());
    }

    @PostMapping
    public ResponseEntity<RepositoryLinkResponse> link(@PathVariable Long projectId,
                                                       @Valid @RequestBody CreateRepositoryLinkRequest request,
                                                       @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(webhookService.linkRepository(projectId, request, principal.getId()));
    }

    @DeleteMapping("/{linkId}")
    public ResponseEntity<Void> unlink(@PathVariable Long projectId,
                                       @PathVariable Long linkId,
                                       @AuthenticationPrincipal UserPrincipal principal) {
        webhookService.unlinkRepository(projectId, linkId, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{linkId}/simulate")
    public WebhookIngestResponse simulate(@PathVariable Long projectId,
                                          @PathVariable Long linkId,
                                          @Valid @RequestBody SimulateWebhookRequest request,
                                          @AuthenticationPrincipal UserPrincipal principal) {
        return webhookService.simulateWebhookEvent(projectId, linkId, request, principal.getId());
    }
}
