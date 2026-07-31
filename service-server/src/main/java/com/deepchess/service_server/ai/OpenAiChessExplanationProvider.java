package com.deepchess.service_server.ai;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.deepchess.service_server.config.AiExplanationProperties;
import com.deepchess.service_server.exception.AiFeatureDisabledException;
import com.deepchess.service_server.exception.ChessExplanationProviderException;

@Component
@ConditionalOnProperty(
        name = "deepchess.ai.provider",
        havingValue = "openai")
public class OpenAiChessExplanationProvider implements ChessExplanationProvider {

    private final ObjectProvider<OpenAiResponsesGateway> gatewayProvider;
    private final AiExplanationProperties properties;

    public OpenAiChessExplanationProvider(
            ObjectProvider<OpenAiResponsesGateway> gatewayProvider,
            AiExplanationProperties properties) {
        this.gatewayProvider = gatewayProvider;
        this.properties = properties;
    }

    @Override
    public ChessExplanationResult explain(ChessExplanationPrompt prompt) {
        if (!properties.enabled()) {
            throw new AiFeatureDisabledException();
        }
        OpenAiResponsesGateway gateway = gatewayProvider.getIfAvailable();
        if (gateway == null) {
            throw new ChessExplanationProviderException(
                    "AI_CONFIGURATION_ERROR",
                    "OpenAI 연결 설정이 준비되지 않았습니다.",
                    null);
        }
        try {
            OpenAiExplanationResponse response = gateway.createExplanation(prompt);
            OpenAiExplanationOutput output = response.output();
            if (output == null) {
                throw new OpenAiGatewayException(
                        OpenAiGatewayException.Kind.INVALID_RESPONSE,
                        "OpenAI 구조화 응답이 비어 있습니다.");
            }
            return new ChessExplanationResult(
                    output.summary,
                    copy(output.whyBest),
                    output.mainLine,
                    copy(output.concepts),
                    output.difficulty == null ? null : output.difficulty.value(),
                    response.inputTokens(),
                    response.cachedInputTokens(),
                    response.outputTokens(),
                    response.reasoningTokens(),
                    null,
                    response.latencyMs());
        } catch (OpenAiGatewayException exception) {
            throw mapException(exception);
        }
    }

    @Override
    public String providerName() {
        return "openai";
    }

    @Override
    public String modelName() {
        return properties.model();
    }

    private List<String> copy(List<String> values) {
        return values == null ? null : List.copyOf(values);
    }

    private ChessExplanationProviderException mapException(OpenAiGatewayException exception) {
        return switch (exception.kind()) {
            case RATE_LIMIT -> new ChessExplanationProviderException(
                    "AI_RATE_LIMITED",
                    "AI 해설 요청이 많습니다. 잠시 후 다시 시도해 주세요.",
                    exception);
            case TIMEOUT -> new ChessExplanationProviderException(
                    "AI_TIMEOUT",
                    "AI 해설 요청 시간이 초과되었습니다. 다시 시도해 주세요.",
                    exception);
            case SERVER, NETWORK -> new ChessExplanationProviderException(
                    "AI_PROVIDER_UNAVAILABLE",
                    "AI 해설 서비스에 일시적인 문제가 발생했습니다.",
                    exception);
            case INVALID_RESPONSE -> new ChessExplanationProviderException(
                    "AI_INVALID_RESPONSE",
                    "AI 해설 응답 형식이 올바르지 않습니다.",
                    exception);
        };
    }
}
