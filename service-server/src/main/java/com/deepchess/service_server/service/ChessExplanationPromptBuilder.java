package com.deepchess.service_server.service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.deepchess.service_server.ai.ChessExplanationPrompt;
import com.deepchess.service_server.entity.Analysis;
import com.deepchess.service_server.entity.Position;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class ChessExplanationPromptBuilder {

    private static final String INSTRUCTIONS = """
            당신은 Stockfish 분석 결과를 설명하는 체스 해설자다.
            Stockfish 결과를 권위 있는 분석으로 취급하고 별도의 최선수를 제안하지 마라.
            입력된 후보 수와 PV 밖의 전술이나 수순을 사실처럼 만들지 마라.
            평가는 항상 백 관점이며 양수는 백 우세, 음수는 흑 우세다.
            메이트 점수는 강제 메이트의 방향과 의미를 정확히 설명하라.
            요청된 설명 수준과 언어에 맞추고 한국어에서는 기물명과 수 표기를 일관되게 사용하라.
            difficulty는 beginner, intermediate, advanced 중 하나를 그대로 사용하고 번역하지 마라.
            전체 게임을 추측하지 말고 제공된 현재 포지션과 분석 정보만 사용하라.
            간결하게 작성하고 지정된 JSON 구조 외의 텍스트를 반환하지 마라.
            """;

    private final ObjectMapper objectMapper;

    public ChessExplanationPromptBuilder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ChessExplanationPrompt build(
            Long gameId,
            Position position,
            Analysis analysis,
            String level,
            String language) {
        String sideToMove = sideToMove(position.getFen());
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("fen", position.getFen());
        input.put("sideToMove", sideToMove);
        input.put("lastMoveSan", position.getMoveSan());
        input.put("engineScoreWhitePerspective", analysis.getEngineScore());
        input.put("mateScore", isMateScore(analysis.getEngineScore()));
        input.put("bestMoveUci", analysis.getBestMoveUci());
        input.put("analysisDepth", analysis.getDepth());
        input.put("candidatesAndPv", analysis.getAnalysisDetail());
        input.put("explanationLevel", level);
        input.put("language", language);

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
                language,
                INSTRUCTIONS,
                toJson(input));
    }

    private String sideToMove(String fen) {
        if (fen == null) {
            return "unknown";
        }
        String[] fields = fen.trim().split("\\s+");
        if (fields.length < 2) {
            return "unknown";
        }
        return "b".equals(fields[1]) ? "black" : "white";
    }

    private boolean isMateScore(String score) {
        return score != null && score.trim().toUpperCase().startsWith("M");
    }

    private String toJson(Map<String, Object> input) {
        try {
            return objectMapper.writeValueAsString(input);
        } catch (JacksonException exception) {
            throw new IllegalStateException("AI 해설 프롬프트 입력을 만들 수 없습니다.", exception);
        }
    }
}
