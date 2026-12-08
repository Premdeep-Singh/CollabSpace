package com.colabspace.repository;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class RepositoryDtos {

    private RepositoryDtos() {}

    public record CreateRepositoryLinkRequest(
            @NotBlank @Size(max = 120) @Pattern(regexp = "^[a-zA-Z0-9._-]+$") String repoOwner,
            @NotBlank @Size(max = 120) @Pattern(regexp = "^[a-zA-Z0-9._-]+$") String repoName,
            @NotBlank @Size(min = 12, max = 200) String webhookSecret
    ) {}

    public record SimulateWebhookRequest(
            @NotBlank String eventType,
            String branch,
            String message,
            String actor
    ) {}

    public record RepositoryLinkResponse(
            Long id,
            Long projectId,
            String repoOwner,
            String repoName,
            String repoUrl,
            String webhookEndpointPath,
            boolean secretConfigured,
            Instant createdAt
    ) {
        public static RepositoryLinkResponse from(RepositoryLink link) {
            return new RepositoryLinkResponse(
                    link.getId(),
                    link.getProject().getId(),
                    link.getRepoOwner(),
                    link.getRepoName(),
                    link.getRepoUrl(),
                    "/api/webhooks/github/" + link.getProject().getId(),
                    link.getWebhookSecret() != null && !link.getWebhookSecret().isBlank(),
                    link.getCreatedAt()
            );
        }
    }

    public record WebhookIngestResponse(
            String status,
            String eventType,
            String summary,
            Long activityEventId
    ) {}
}
