package com.deepchess.service_server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import com.deepchess.service_server.ai.ChessExplanationPrompt;
import com.deepchess.service_server.ai.ChessExplanationResult;
import com.deepchess.service_server.ai.OpenAiChessExplanationProvider;
import com.deepchess.service_server.ai.OpenAiExplanationOutput;
import com.deepchess.service_server.ai.OpenAiExplanationDifficulty;
import com.deepchess.service_server.ai.OpenAiExplanationResponse;
import com.deepchess.service_server.ai.OpenAiGatewayException;
import com.deepchess.service_server.ai.OpenAiResponsesGateway;
import com.deepchess.service_server.config.AiExplanationProperties;
import com.deepchess.service_server.exception.AiFeatureDisabledException;
import com.deepchess.service_server.exception.ChessExplanationProviderException;

class OpenAiChessExplanationProviderTests {

    @Test
    void mapsStructuredOutputUsageAndConfiguredModel() {
        OpenAiExplanationOutput output = new OpenAiExplanationOutput();
        output.summary = "요약";
        output.whyBest = List.of("이유");
        output.mainLine = "수순";
        output.concepts = List.of("중앙 통제");
        output.difficulty = OpenAiExplanationDifficulty.beginner;
        OpenAiResponsesGateway gateway = prompt -> new OpenAiExplanationResponse(
                output,
                120L,
                20L,
                40L,
                10L,
                321L);
        OpenAiChessExplanationProvider provider = provider(gateway, true);

        ChessExplanationResult result = provider.explain(prompt());

        assertThat(provider.providerName()).isEqualTo("openai");
        assertThat(provider.modelName()).isEqualTo("gpt-5-mini");
        assertThat(result.summary()).isEqualTo("요약");
        assertThat(result.inputTokens()).isEqualTo(120L);
        assertThat(result.cachedInputTokens()).isEqualTo(20L);
        assertThat(result.outputTokens()).isEqualTo(40L);
        assertThat(result.reasoningTokens()).isEqualTo(10L);
        assertThat(result.latencyMs()).isEqualTo(321L);
        assertThat(result.estimatedCost()).isNull();
    }

    @Test
    void disabledFeatureDoesNotCallGateway() {
        OpenAiResponsesGateway gateway = mock(OpenAiResponsesGateway.class);
        OpenAiChessExplanationProvider provider = provider(gateway, false);

        assertThatThrownBy(() -> provider.explain(prompt()))
                .isInstanceOf(AiFeatureDisabledException.class);
    }

    @Test
    void rateLimitTimeoutServerAndInvalidResponsesUseSafeErrorCodes() {
        assertMappedError(
                OpenAiGatewayException.Kind.RATE_LIMIT,
                "AI_RATE_LIMITED");
        assertMappedError(
                OpenAiGatewayException.Kind.TIMEOUT,
                "AI_TIMEOUT");
        assertMappedError(
                OpenAiGatewayException.Kind.SERVER,
                "AI_PROVIDER_UNAVAILABLE");
        assertMappedError(
                OpenAiGatewayException.Kind.NETWORK,
                "AI_PROVIDER_UNAVAILABLE");
        assertMappedError(
                OpenAiGatewayException.Kind.INVALID_RESPONSE,
                "AI_INVALID_RESPONSE");
    }

    private void assertMappedError(OpenAiGatewayException.Kind kind, String expectedCode) {
        OpenAiResponsesGateway gateway = prompt -> {
            throw new OpenAiGatewayException(kind, "내부 오류");
        };
        assertThatThrownBy(() -> provider(gateway, true).explain(prompt()))
                .isInstanceOfSatisfying(
                        ChessExplanationProviderException.class,
                        exception -> assertThat(exception.code()).isEqualTo(expectedCode));
    }

    @SuppressWarnings("unchecked")
    private OpenAiChessExplanationProvider provider(
            OpenAiResponsesGateway gateway,
            boolean enabled) {
        ObjectProvider<OpenAiResponsesGateway> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(gateway);
        return new OpenAiChessExplanationProvider(
                provider,
                properties(enabled));
    }

    private AiExplanationProperties properties(boolean enabled) {
        return new AiExplanationProperties(
                enabled,
                "openai",
                "gpt-5-mini",
                "v1",
                250,
                "low",
                30);
    }

    private ChessExplanationPrompt prompt() {
        return new ChessExplanationPrompt(
                1L,
                2L,
                "fen",
                "e4",
                "0.2",
                "e2e4",
                18,
                "{}",
                "beginner",
                "ko",
                "instructions",
                "{\"fen\":\"fen\"}");
    }
}
