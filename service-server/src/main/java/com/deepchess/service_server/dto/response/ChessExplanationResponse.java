package com.deepchess.service_server.dto.response;

import java.util.List;

import com.deepchess.service_server.ai.ChessExplanationResult;

public record ChessExplanationResponse(
        String summary,
        List<String> whyBest,
        String mainLine,
        List<String> concepts,
        String difficulty,
        boolean cached) {

    public static ChessExplanationResponse from(ChessExplanationResult result) {
        return new ChessExplanationResponse(
                result.summary(),
                result.whyBest(),
                result.mainLine(),
                result.concepts(),
                result.difficulty(),
                false);
    }
}
