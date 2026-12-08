package com.colabspace.ai;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class AiDtos {

    private AiDtos() {}

    public record AiAnalyzeRequest(
            @NotNull AiAnalysisType analysisType,
            boolean consentConfirmed,
            @Size(max = 500) String focusQuestion
    ) {}

    public record EntityReference(
            String type,
            Long id,
            String label
    ) {}

    public record DiscussionDigestItem(
            Long discussionId,
            String title,
            String status,
            String takeaway
    ) {}

    public record RiskItem(
            String targetType,
            Long targetId,
            String label,
            String severity,
            String reason
    ) {}

    public record RecommendationItem(
            String title,
            String rationale,
            String priority,
            List<EntityReference> references
    ) {}

    public record AiStructuredOutput(
            String executiveSummary,
            List<String> highlights,
            List<DiscussionDigestItem> discussionConclusions,
            List<RiskItem> overdueAndBlockedItems,
            List<RecommendationItem> recommendations
    ) {}

    public record AiAnalysisResponse(
            Long logId,
            Long projectId,
            AiAnalysisType analysisType,
            String providerUsed,
            AiStructuredOutput output,
            Instant createdAt
    ) {}

    public record AiStatusResponse(
            boolean projectAiEnabled,
            boolean liveProviderConfigured,
            String configuredModel
    ) {}
}
