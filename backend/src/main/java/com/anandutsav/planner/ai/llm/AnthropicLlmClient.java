package com.anandutsav.planner.ai.llm;

import com.anandutsav.planner.ai.AiProperties;
import com.anandutsav.planner.common.Errors.AiException;
import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import java.time.Duration;

/** Claude via the official Anthropic Java SDK, using structured outputs so replies always match the record schema. */
public class AnthropicLlmClient implements LlmClient {
    private final AnthropicClient client;
    private final AiProperties props;

    public AnthropicLlmClient(AiProperties props) {
        this.props = props;
        AnthropicOkHttpClient.Builder builder = AnthropicOkHttpClient.builder()
                .apiKey(props.apiKey())
                .timeout(Duration.ofSeconds(Math.max(10, props.timeoutSeconds())))
                .maxRetries(1);
        if (props.baseUrl() != null && !props.baseUrl().isBlank()) builder.baseUrl(props.baseUrl());
        this.client = builder.build();
    }

    @Override
    public <T> T complete(String systemPrompt, String userPrompt, Class<T> responseType) {
        StructuredMessageCreateParams<T> params = MessageCreateParams.builder()
                .model(props.model())
                .maxTokens(props.maxTokens())
                .system(systemPrompt)
                .outputConfig(responseType)
                .addUserMessage(userPrompt)
                .build();
        try {
            StructuredMessage<T> message = client.messages().create(params);
            StopReason stop = message.stopReason().orElse(null);
            if (StopReason.REFUSAL.equals(stop)) throw new AiException("The AI provider declined this request.");
            if (StopReason.MAX_TOKENS.equals(stop)) throw new AiException("The AI response was cut off. Try a shorter trip or raise LLM_MAX_TOKENS.");
            return message.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(text -> text.text())
                    .findFirst()
                    .orElseThrow(() -> new AiException("The AI provider returned an empty response."));
        } catch (UnauthorizedException e) {
            throw new AiException("The AI provider rejected the API key. Check LLM_API_KEY.", e);
        } catch (RateLimitException e) {
            throw new AiException("The AI provider is rate limiting requests. Try again in a minute.", e);
        } catch (AnthropicServiceException e) {
            throw new AiException("The AI provider returned an error (HTTP " + e.statusCode() + ").", e);
        } catch (AnthropicIoException e) {
            throw new AiException("Could not reach the AI provider, or the request timed out.", e);
        }
    }
}
