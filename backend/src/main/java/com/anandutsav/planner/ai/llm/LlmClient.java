package com.anandutsav.planner.ai.llm;

/** Provider-neutral port: one prompt in, one schema-constrained object out. Add a provider by implementing this. */
public interface LlmClient {
    <T> T complete(String systemPrompt, String userPrompt, Class<T> responseType);
}
