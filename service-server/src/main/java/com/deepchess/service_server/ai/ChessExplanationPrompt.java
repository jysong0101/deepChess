package com.deepchess.service_server.ai;

public record ChessExplanationPrompt(
        Long gameId,
        Long positionId,
        String fen,
        String moveSan,
        String engineScore,
        String bestMoveUci,
        Integer depth,
        String analysisDetail,
        String level,
        String language,
        String instructions,
        String userInput) {
}
