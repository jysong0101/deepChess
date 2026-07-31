package com.deepchess.service_server.service;

import org.springframework.stereotype.Component;

import com.deepchess.service_server.ai.ChessExplanationPrompt;
import com.deepchess.service_server.entity.Analysis;
import com.deepchess.service_server.entity.Position;

@Component
public class ChessExplanationPromptBuilder {

    public ChessExplanationPrompt build(
            Long gameId,
            Position position,
            Analysis analysis,
            String level,
            String language) {
        return new ChessExplanationPrompt(
                gameId,
                position.getPositionId(),
                position.getFen(),
                position.getMoveSan(),
                analysis.getEngineScore(),
                analysis.getBestMoveUci(),
                analysis.getDepth(),
                analysis.getAnalysisDetail(),
                level,
                language);
    }
}
