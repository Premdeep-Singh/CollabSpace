package com.colabspace.ai;

import com.colabspace.ai.AiContextBuilder.ProjectContextSnapshot;
import com.colabspace.ai.AiDtos.AiStructuredOutput;

public interface AiProviderClient {

    record ProviderResult(
            String providerName,
            AiStructuredOutput output
    ) {}

    boolean isConfigured();

    ProviderResult analyze(ProjectContextSnapshot snapshot);
}
