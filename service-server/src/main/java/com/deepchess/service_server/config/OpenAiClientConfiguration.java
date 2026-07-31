package com.deepchess.service_server.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.deepchess.service_server.ai.AiTraceLogger;
import com.deepchess.service_server.ai.OpenAiResponsesGateway;
import com.deepchess.service_server.ai.SdkOpenAiResponsesGateway;

@Configuration
@ConditionalOnProperty(
        name = "deepchess.ai.provider",
        havingValue = "openai")
public class OpenAiClientConfiguration {

    @Bean
    @ConditionalOnProperty(
            name = "deepchess.ai.enabled",
            havingValue = "true")
    public OpenAIClient openAIClient(
            AiExplanationProperties properties,
            @Value("${OPENAI_API_KEY:}") String apiKey) {
        if (!"openai".equalsIgnoreCase(properties.provider())) {
            throw new IllegalStateException(
                    "OpenAI client는 openai Provider에서만 생성할 수 있습니다.");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "OpenAI Provider를 사용하려면 OPENAI_API_KEY가 필요합니다.");
        }
        if (properties.model() == null || properties.model().isBlank()) {
            throw new IllegalStateException("DEEPCHESS_AI_MODEL은 비워둘 수 없습니다.");
        }
        if (properties.maxOutputTokens() <= 0) {
            throw new IllegalStateException(
                    "DEEPCHESS_AI_MAX_OUTPUT_TOKENS는 1 이상이어야 합니다.");
        }
        if (properties.reasoningEffort() == null
                || properties.reasoningEffort().isBlank()) {
            throw new IllegalStateException(
                    "DEEPCHESS_AI_REASONING_EFFORT는 비워둘 수 없습니다.");
        }
        if (properties.timeoutSeconds() <= 0) {
            throw new IllegalStateException("AI 요청 timeout은 1초 이상이어야 합니다.");
        }
        return OpenAIOkHttpClient.builder()
                .apiKey(apiKey)
                .maxRetries(1)
                .timeout(Duration.ofSeconds(properties.timeoutSeconds()))
                .build();
    }

    @Bean
    @ConditionalOnProperty(
            name = "deepchess.ai.enabled",
            havingValue = "true")
    public OpenAiResponsesGateway openAiResponsesGateway(
            OpenAIClient client,
            AiExplanationProperties properties,
            AiTraceLogger traceLogger) {
        return new SdkOpenAiResponsesGateway(client, properties, traceLogger);
    }
}
