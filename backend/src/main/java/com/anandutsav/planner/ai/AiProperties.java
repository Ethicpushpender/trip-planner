package com.anandutsav.planner.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** LLM configuration. The API key only ever lives in the backend environment (LLM_API_KEY). */
@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(String provider, String apiKey, String model, String baseUrl, int timeoutSeconds, long maxTokens) {
    public boolean live() {
        return "anthropic".equalsIgnoreCase(provider) && apiKey != null && !apiKey.isBlank();
    }
}
