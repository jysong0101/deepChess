package com.deepchess.service_server;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.deepchess.service_server.ai.ChessExplanationPrompt;
import com.deepchess.service_server.entity.Analysis;
import com.deepchess.service_server.entity.Position;
import com.deepchess.service_server.service.ChessExplanationPromptBuilder;

import tools.jackson.databind.ObjectMapper;

class ChessExplanationPromptBuilderTests {

    private final ChessExplanationPromptBuilder builder =
            new ChessExplanationPromptBuilder(new ObjectMapper());

    @Test
    void promptContainsOnlyCurrentPositionAndAuthoritativeStockfishData() {
        Position position = Position.builder()
                .fen("board b - - 0 12")
                .moveSan("Nf3")
                .build();
        Analysis analysis = Analysis.builder()
                .position(position)
                .engineScore("M3")
                .bestMoveUci("e2e4")
                .depth(22)
                .analysisDetail("{\"top_moves\":[{\"pv\":[\"e4\",\"e5\"]}]}")
                .build();

        ChessExplanationPrompt prompt =
                builder.build(1L, position, analysis, "beginner", "ko");

        assertThat(prompt.instructions())
                .contains("Stockfish", "별도의 최선수를 제안하지 마라", "PV 밖")
                .contains("백 관점", "JSON 구조");
        assertThat(prompt.userInput())
                .contains("\"sideToMove\":\"black\"")
                .contains("\"mateScore\":true")
                .contains("\"analysisDepth\":22")
                .contains("top_moves")
                .doesNotContain("pgn");
    }
}
