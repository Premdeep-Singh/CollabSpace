package com.colabspace.ai;

import com.colabspace.ai.AiDtos.AiAnalysisResponse;
import com.colabspace.ai.AiDtos.AiAnalyzeRequest;
import com.colabspace.ai.AiDtos.AiStatusResponse;
import com.colabspace.auth.UserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/ai")
public class AiAssistantController {

    private final AiAssistantService aiService;

    public AiAssistantController(AiAssistantService aiService) {
        this.aiService = aiService;
    }

    @GetMapping("/status")
    public AiStatusResponse status(@PathVariable Long projectId,
                                   @AuthenticationPrincipal UserPrincipal principal) {
        return aiService.getStatus(projectId, principal.getId());
    }

    @PostMapping("/analyze")
    public AiAnalysisResponse analyze(@PathVariable Long projectId,
                                      @Valid @RequestBody AiAnalyzeRequest request,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        return aiService.analyze(projectId, request, principal.getId());
    }

    @GetMapping("/history")
    public List<AiAnalysisResponse> history(@PathVariable Long projectId,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        return aiService.listHistory(projectId, principal.getId());
    }
}
