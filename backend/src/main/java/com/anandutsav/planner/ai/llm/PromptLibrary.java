package com.anandutsav.planner.ai.llm;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Loads prompt templates from classpath:/prompts so wording can change without touching business logic. */
@Component
public class PromptLibrary {
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public String get(String name) {
        return cache.computeIfAbsent(name, n -> {
            try (var in = new ClassPathResource("prompts/" + n + ".md").getInputStream()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException("Missing prompt template: " + n, e);
            }
        });
    }

    public String render(String name, Map<String, String> vars) {
        String text = get(name);
        for (var e : vars.entrySet()) text = text.replace("{{" + e.getKey() + "}}", e.getValue() == null ? "" : e.getValue());
        return text;
    }
}
