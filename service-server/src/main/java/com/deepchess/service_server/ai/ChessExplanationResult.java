package com.deepchess.service_server.ai;

import java.math.BigDecimal;
import java.util.List;

public record ChessExplanationResult(
        String summary,
        List<String> whyBest,
        String mainLine,
        List<String> concepts,
        String difficulty,
        Long inputTokens,
        Long cachedInputTokens,
        Long outputTokens,
        Long reasoningTokens,
        BigDecimal estimatedCost,
        Long latencyMs) {

    public ChessExplanationResult(
            String summary,
            List<String> whyBest,
            String mainLine,
            List<String> concepts,
            String difficulty) {
        this(
                summary,
                whyBest,
                mainLine,
                concepts,
                difficulty,
                null,
                null,
                null,
                null,
                null,
                null);
    }
}
