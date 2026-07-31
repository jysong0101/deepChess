package com.deepchess.service_server.ai;

public record OpenAiExplanationResponse(
        OpenAiExplanationOutput output,
        Long inputTokens,
        Long cachedInputTokens,
        Long outputTokens,
        Long reasoningTokens,
        Long latencyMs) {
}
