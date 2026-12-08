package com.colabspace.ai;

import com.colabspace.ai.AiContextBuilder.ProjectContextSnapshot;
import com.colabspace.ai.AiDtos.AiStructuredOutput;
import com.colabspace.common.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Spring AI-compatible provider calling an OpenAI-compatible /chat/completions endpoint
 * with structured JSON output validation.
 */
@Component
public class OpenAiCompatibleAiProvider implements AiProviderClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleAiProvider.class);

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public OpenAiCompatibleAiProvider(AppProperties appProperties, ObjectMapper objectMapper) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMs = Math.max(5, appProperties.getAi().getTimeoutSeconds()) * 1000;
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public boolean isConfigured() {
        String key = appProperties.getAi().getApiKey();
        return key != null && !key.isBlank();
    }

    @Override
    public ProviderResult analyze(ProjectContextSnapshot snapshot) {
        String baseUrl = appProperties.getAi().getBaseUrl().replaceAll("/+$", "");
        String model = appProperties.getAi().getModel();
        String apiKey = appProperties.getAi().getApiKey();

        try {
            String contextJson = objectMapper.writeValueAsString(snapshot);
            String systemPrompt = """
                    You are ColabSpace's read-only assistive AI collaborator.
                    Analyze ONLY the supplied project context JSON and return strict valid JSON matching this schema:
                    {
                      "executiveSummary": "string",
                      "highlights": ["string"],
                      "discussionConclusions": [{"discussionId": 1, "title": "string", "status": "OPEN|RESOLVED", "takeaway": "string"}],
                      "overdueAndBlockedItems": [{"targetType": "TASK|DISCUSSION", "targetId": 1, "label": "string", "severity": "HIGH|MEDIUM|LOW", "reason": "string"}],
                      "recommendations": [{"title": "string", "rationale": "string", "priority": "HIGH|MEDIUM|LOW", "references": [{"type": "TASK|DISCUSSION|ACTIVITY", "id": 1, "label": "string"}]}]
                    }
                    Never invent IDs or suggest modifying source code autonomously.
                    """;

            Map<String, Object> body = Map.of(
                    "model", model,
                    "temperature", 0.2,
                    "response_format", Map.of("type", "json_object"),
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", "Analyze project context:\n" + contextJson)
                    )
            );

            String rawResponse = restClient.post()
                    .uri(baseUrl + "/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(rawResponse);
            String content = root.path("choices").path(0).path("message").path("content").asText();
            AiStructuredOutput parsed = objectMapper.readValue(content, AiStructuredOutput.class);
            AiStructuredOutput sanitized = sanitize(parsed);
            return new ProviderResult("openai-compatible:" + model, sanitized);
        } catch (Exception ex) {
            log.warn("Live AI provider call failed ({}); falling back to offline analyzer", ex.getMessage());
            return null;
        }
    }

    private AiStructuredOutput sanitize(AiStructuredOutput raw) {
        return new AiStructuredOutput(
                raw.executiveSummary() != null ? raw.executiveSummary() : "Summary generated.",
                raw.highlights() != null ? raw.highlights() : List.of(),
                raw.discussionConclusions() != null ? raw.discussionConclusions() : List.of(),
                raw.overdueAndBlockedItems() != null ? raw.overdueAndBlockedItems() : List.of(),
                raw.recommendations() != null ? raw.recommendations() : List.of()
        );
    }
}
