package com.deepchess.service_server.ai;

import java.net.SocketTimeoutException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    private final AiTraceLogger traceLogger;

    public SdkOpenAiResponsesGateway(
            OpenAIClient client,
            AiExplanationProperties properties,
            AiTraceLogger traceLogger) {
        this.client = client;
        this.properties = properties;
        this.traceLogger = traceLogger;
    }

    @Override
    public OpenAiExplanationResponse createExplanation(ChessExplanationPrompt prompt) {
        long startedAt = System.nanoTime();
        String traceId = traceLogger.newTraceId();
        traceLogger.write("request_started", traceId, requestDetails(prompt));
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
            traceLogger.write(
                    "response_received",
                    traceId,
                    responseDetails(response, startedAt));
            if (response.status()
                    .map(status -> "incomplete".equals(status.asString()))
                    .orElse(false)) {
                String reason = response.incompleteDetails()
                        .flatMap(details -> details.reason())
                        .map(Object::toString)
                        .orElse("unknown");
                throw new OpenAiGatewayException(
                        OpenAiGatewayException.Kind.INVALID_RESPONSE,
                        "OpenAI 응답이 완료되지 않았습니다: " + reason);
            }
            OpenAiExplanationOutput output = response.output().stream()
                    .flatMap(item -> item.message().stream())
                    .flatMap(message -> message.content().stream())
                    .flatMap(content -> content.outputText().stream())
                    .findFirst()
                    .orElseThrow(() -> new OpenAiGatewayException(
                            OpenAiGatewayException.Kind.INVALID_RESPONSE,
                            "OpenAI 응답에 구조화된 해설이 없습니다."));
            List<String> validationIssues = validationIssues(output);
            if (!validationIssues.isEmpty()) {
                traceLogger.write("validation_failed", traceId, Map.of(
                        "issues", validationIssues,
                        "output", outputDetails(output)));
            }
            Optional<ResponseUsage> usage = response.usage();
            OpenAiExplanationResponse result = new OpenAiExplanationResponse(
                    output,
                    usage.map(ResponseUsage::inputTokens).orElse(null),
                    usage.map(value -> value.inputTokensDetails().cachedTokens()).orElse(null),
                    usage.map(ResponseUsage::outputTokens).orElse(null),
                    usage.map(value -> value.outputTokensDetails().reasoningTokens()).orElse(null),
                    (System.nanoTime() - startedAt) / 1_000_000);
            traceLogger.write("request_finished", traceId, Map.of(
                    "latencyMs", result.latencyMs()));
            return result;
        } catch (OpenAiGatewayException exception) {
            traceLogger.writeFailure(
                    "request_failed",
                    traceId,
                    exception,
                    Map.of("kind", exception.kind().name()));
            throw exception;
        } catch (RateLimitException exception) {
            traceFailure(traceId, exception, "RATE_LIMIT");
            throw new OpenAiGatewayException(
                    OpenAiGatewayException.Kind.RATE_LIMIT,
                    "OpenAI 요청 한도를 초과했습니다.",
                    exception);
        } catch (InternalServerException exception) {
            traceFailure(traceId, exception, "SERVER");
            throw new OpenAiGatewayException(
                    OpenAiGatewayException.Kind.SERVER,
                    "OpenAI 서버 오류가 발생했습니다.",
                    exception);
        } catch (OpenAIIoException exception) {
            OpenAiGatewayException.Kind kind = hasTimeoutCause(exception)
                    ? OpenAiGatewayException.Kind.TIMEOUT
                    : OpenAiGatewayException.Kind.NETWORK;
            traceFailure(traceId, exception, kind.name());
            throw new OpenAiGatewayException(kind, "OpenAI 네트워크 요청에 실패했습니다.", exception);
        } catch (OpenAIInvalidDataException exception) {
            traceFailure(traceId, exception, "INVALID_RESPONSE");
            throw new OpenAiGatewayException(
                    OpenAiGatewayException.Kind.INVALID_RESPONSE,
                    "OpenAI 구조화 응답을 해석할 수 없습니다.",
                    exception);
        } catch (OpenAIException exception) {
            traceFailure(traceId, exception, "SERVER");
            throw new OpenAiGatewayException(
                    OpenAiGatewayException.Kind.SERVER,
                    "OpenAI 요청 처리 중 오류가 발생했습니다.",
                    exception);
        }
    }

    private Map<String, Object> requestDetails(ChessExplanationPrompt prompt) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("provider", "openai");
        details.put("model", properties.model());
        details.put("promptVersion", properties.promptVersion());
        details.put("maxOutputTokens", properties.maxOutputTokens());
        details.put("reasoningEffort", properties.reasoningEffort());
        details.put("gameId", prompt.gameId());
        details.put("positionId", prompt.positionId());
        if (traceLogger.includeContent()) {
            details.put("instructions", prompt.instructions());
            details.put("input", prompt.userInput());
        }
        return details;
    }

    private Map<String, Object> responseDetails(
            StructuredResponse<OpenAiExplanationOutput> response,
            long startedAt) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("responseId", response.id());
        details.put("status", response.status()
                .map(value -> value.asString())
                .orElse("unknown"));
        details.put("incompleteDetails", response.incompleteDetails()
                .map(Object::toString)
                .orElse(null));
        details.put("latencyMs", (System.nanoTime() - startedAt) / 1_000_000);
        response.usage().ifPresent(usage -> {
            details.put("inputTokens", usage.inputTokens());
            details.put("cachedInputTokens", usage.inputTokensDetails().cachedTokens());
            details.put("outputTokens", usage.outputTokens());
            details.put("reasoningTokens", usage.outputTokensDetails().reasoningTokens());
        });
        if (traceLogger.includeContent()) {
            details.put(
                    "rawResponse",
                    response.rawResponse() == null
                            ? null
                            : response.rawResponse().toString());
        }
        return details;
    }

    private Map<String, Object> outputDetails(OpenAiExplanationOutput output) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("summary", output.summary);
        details.put("whyBest", output.whyBest);
        details.put("mainLine", output.mainLine);
        details.put("concepts", output.concepts);
        details.put(
                "difficulty",
                output.difficulty == null ? null : output.difficulty.value());
        return details;
    }

    private List<String> validationIssues(OpenAiExplanationOutput output) {
        java.util.ArrayList<String> issues = new java.util.ArrayList<>();
        if (output.summary == null || output.summary.isBlank()) {
            issues.add("summary is blank");
        }
        if (output.whyBest == null || output.whyBest.isEmpty()) {
            issues.add("whyBest is empty");
        }
        if (output.mainLine == null || output.mainLine.isBlank()) {
            issues.add("mainLine is blank");
        }
        if (output.concepts == null || output.concepts.isEmpty()) {
            issues.add("concepts is empty");
        }
        if (output.difficulty == null) {
            issues.add("difficulty is invalid: " + output.difficulty);
        }
        return List.copyOf(issues);
    }

    private void traceFailure(
            String traceId,
            Throwable exception,
            String kind) {
        traceLogger.writeFailure(
                "request_failed",
                traceId,
                exception,
                Map.of("kind", kind));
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
