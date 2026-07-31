package com.deepchess.service_server.ai;

import java.net.SocketTimeoutException;
import java.util.Optional;

import com.deepchess.service_server.config.AiExplanationProperties;
import com.openai.client.OpenAIClient;
import com.openai.errors.InternalServerException;
import com.openai.errors.OpenAIIoException;
import com.openai.errors.OpenAIException;
import com.openai.errors.OpenAIInvalidDataException;
import com.openai.errors.RateLimitException;
import com.openai.models.Reasoning;
import com.openai.models.ReasoningEffort;
import com.openai.models.responses.ResponseCreateParams;
import com.openai.models.responses.ResponseUsage;
import com.openai.models.responses.StructuredResponse;
import com.openai.models.responses.StructuredResponseCreateParams;

public class SdkOpenAiResponsesGateway implements OpenAiResponsesGateway {

    private final OpenAIClient client;
    private final AiExplanationProperties properties;

    public SdkOpenAiResponsesGateway(
            OpenAIClient client,
            AiExplanationProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public OpenAiExplanationResponse createExplanation(ChessExplanationPrompt prompt) {
        long startedAt = System.nanoTime();
        try {
            StructuredResponseCreateParams<OpenAiExplanationOutput> params =
                    ResponseCreateParams.builder()
                            .instructions(prompt.instructions())
                            .input(prompt.userInput())
                            .text(OpenAiExplanationOutput.class)
                            .model(properties.model())
                            .maxOutputTokens(properties.maxOutputTokens())
                            .reasoning(Reasoning.builder()
                                    .effort(ReasoningEffort.of(properties.reasoningEffort()))
                                    .build())
                            .store(false)
                            .build();
            StructuredResponse<OpenAiExplanationOutput> response =
                    client.responses().create(params);
            OpenAiExplanationOutput output = response.output().stream()
                    .flatMap(item -> item.message().stream())
                    .flatMap(message -> message.content().stream())
                    .flatMap(content -> content.outputText().stream())
                    .findFirst()
                    .orElseThrow(() -> new OpenAiGatewayException(
                            OpenAiGatewayException.Kind.INVALID_RESPONSE,
                            "OpenAI 응답에 구조화된 해설이 없습니다."));
            Optional<ResponseUsage> usage = response.usage();
            return new OpenAiExplanationResponse(
                    output,
                    usage.map(ResponseUsage::inputTokens).orElse(null),
                    usage.map(value -> value.inputTokensDetails().cachedTokens()).orElse(null),
                    usage.map(ResponseUsage::outputTokens).orElse(null),
                    usage.map(value -> value.outputTokensDetails().reasoningTokens()).orElse(null),
                    (System.nanoTime() - startedAt) / 1_000_000);
        } catch (RateLimitException exception) {
            throw new OpenAiGatewayException(
                    OpenAiGatewayException.Kind.RATE_LIMIT,
                    "OpenAI 요청 한도를 초과했습니다.",
                    exception);
        } catch (InternalServerException exception) {
            throw new OpenAiGatewayException(
                    OpenAiGatewayException.Kind.SERVER,
                    "OpenAI 서버 오류가 발생했습니다.",
                    exception);
        } catch (OpenAIIoException exception) {
            OpenAiGatewayException.Kind kind = hasTimeoutCause(exception)
                    ? OpenAiGatewayException.Kind.TIMEOUT
                    : OpenAiGatewayException.Kind.NETWORK;
            throw new OpenAiGatewayException(kind, "OpenAI 네트워크 요청에 실패했습니다.", exception);
        } catch (OpenAIInvalidDataException exception) {
            throw new OpenAiGatewayException(
                    OpenAiGatewayException.Kind.INVALID_RESPONSE,
                    "OpenAI 구조화 응답을 해석할 수 없습니다.",
                    exception);
        } catch (OpenAIException exception) {
            throw new OpenAiGatewayException(
                    OpenAiGatewayException.Kind.SERVER,
                    "OpenAI 요청 처리 중 오류가 발생했습니다.",
                    exception);
        }
    }

    private boolean hasTimeoutCause(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof SocketTimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
