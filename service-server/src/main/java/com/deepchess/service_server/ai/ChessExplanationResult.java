package com.deepchess.service_server.ai;

import java.util.List;

public record ChessExplanationResult(
        String summary,
        List<String> whyBest,
        String mainLine,
        List<String> concepts,
        String difficulty) {
}
