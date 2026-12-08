package com.colabspace.ai;

import com.colabspace.activity.ActivityEventType;
import com.colabspace.activity.ActivityRecorder;
import com.colabspace.ai.AiContextBuilder.ProjectContextSnapshot;
import com.colabspace.ai.AiDtos.AiAnalysisResponse;
import com.colabspace.ai.AiDtos.AiAnalyzeRequest;
import com.colabspace.ai.AiDtos.AiStatusResponse;
import com.colabspace.ai.AiDtos.AiStructuredOutput;
import com.colabspace.ai.AiProviderClient.ProviderResult;
import com.colabspace.common.ApiException;
import com.colabspace.common.AppProperties;
import com.colabspace.project.Project;
import com.colabspace.project.ProjectAccessGuard;
import com.colabspace.project.ProjectMember;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiAssistantService {

    private final ProjectAccessGuard accessGuard;
    private final AiContextBuilder contextBuilder;
    private final OpenAiCompatibleAiProvider openAiProvider;
    private final OfflineFallbackAiProvider fallbackProvider;
    private final AiAnalysisLogRepository logRepository;
    private final ActivityRecorder activityRecorder;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;

    public AiAssistantService(ProjectAccessGuard accessGuard,
                              AiContextBuilder contextBuilder,
                              OpenAiCompatibleAiProvider openAiProvider,
                              OfflineFallbackAiProvider fallbackProvider,
                              AiAnalysisLogRepository logRepository,
                              ActivityRecorder activityRecorder,
                              AppProperties appProperties,
                              ObjectMapper objectMapper) {
        this.accessGuard = accessGuard;
        this.contextBuilder = contextBuilder;
        this.openAiProvider = openAiProvider;
        this.fallbackProvider = fallbackProvider;
        this.logRepository = logRepository;
        this.activityRecorder = activityRecorder;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public AiStatusResponse getStatus(Long projectId, Long userId) {
        ProjectMember member = accessGuard.requireMembership(projectId, userId);
        return new AiStatusResponse(
                member.getProject().isAiEnabled(),
                openAiProvider.isConfigured(),
                appProperties.getAi().getModel()
        );
    }

    @Transactional
    public AiAnalysisResponse analyze(Long projectId, AiAnalyzeRequest request, Long userId) {
        ProjectMember member = accessGuard.requireMembership(projectId, userId);
        Project project = member.getProject();

        if (!project.isAiEnabled()) {
            throw ApiException.forbidden("AI processing is disabled for this project. A Project Admin must enable it in project settings.");
        }
        if (!request.consentConfirmed()) {
            throw ApiException.badRequest("Explicit user authorization (consentConfirmed=true) is required before processing project context with AI.");
        }

        ProjectContextSnapshot snapshot = contextBuilder.buildSnapshot(
                project,
                request.analysisType(),
                request.focusQuestion()
        );

        ProviderResult result = null;
        if (openAiProvider.isConfigured()) {
            result = openAiProvider.analyze(snapshot);
        }
        if (result == null) {
            result = fallbackProvider.analyze(snapshot);
        }

        AiAnalysisLog savedLog = persistLog(project, member, request.analysisType(), result);

        activityRecorder.record(
                projectId,
                member.getUser(),
                ActivityEventType.AI_ANALYSIS_RUN,
                "AI_ANALYSIS",
                savedLog.getId(),
                "Generated " + request.analysisType().name() + " via " + result.providerName(),
                Map.of("provider", result.providerName(), "type", request.analysisType().name())
        );

        return new AiAnalysisResponse(
                savedLog.getId(),
                projectId,
                savedLog.getAnalysisType(),
                savedLog.getProviderUsed(),
                result.output(),
                savedLog.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<AiAnalysisResponse> listHistory(Long projectId, Long userId) {
        accessGuard.requireMembership(projectId, userId);
        return logRepository.findByProjectIdOrderByCreatedAtDescIdDesc(projectId, PageRequest.of(0, 10))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private AiAnalysisLog persistLog(Project project,
                                     ProjectMember member,
                                     AiAnalysisType type,
                                     ProviderResult result) {
        AiAnalysisLog logEntry = new AiAnalysisLog();
        logEntry.setProject(project);
        logEntry.setRequestedBy(member.getUser());
        logEntry.setAnalysisType(type);
        logEntry.setProviderUsed(result.providerName());
        logEntry.setConsentConfirmed(true);
        logEntry.setSummary(result.output().executiveSummary());
        try {
            logEntry.setResponseJson(objectMapper.writeValueAsString(result.output()));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize AI output", ex);
        }
        return logRepository.save(logEntry);
    }

    private AiAnalysisResponse toResponse(AiAnalysisLog entry) {
        try {
            AiStructuredOutput output = objectMapper.readValue(entry.getResponseJson(), AiStructuredOutput.class);
            return new AiAnalysisResponse(
                    entry.getId(),
                    entry.getProject().getId(),
                    entry.getAnalysisType(),
                    entry.getProviderUsed(),
                    output,
                    entry.getCreatedAt()
            );
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to deserialize AI history entry", ex);
        }
    }
}
