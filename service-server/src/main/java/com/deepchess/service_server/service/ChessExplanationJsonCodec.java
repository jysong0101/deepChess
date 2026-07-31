package com.deepchess.service_server.service;

import java.util.Set;

import org.springframework.stereotype.Component;

import com.deepchess.service_server.ai.ChessExplanationResult;
import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class ChessExplanationJsonCodec {

    private static final Set<String> DIFFICULTIES =
            Set.of("beginner", "intermediate", "advanced");

    private final ObjectMapper objectMapper;

    public String serialize(ChessExplanationResult result) {
        validate(result);
        try {
            return objectMapper.writeValueAsString(result);
        } catch (JacksonException exception) {
            throw new IllegalStateException("AI 해설 응답을 저장할 수 없습니다.", exception);
        }
    }

    public ChessExplanationResult deserialize(String json) {
        try {
            ChessExplanationResult result =
                    objectMapper.readValue(json, ChessExplanationResult.class);
            validate(result);
            return result;
        } catch (JacksonException exception) {
            throw new IllegalStateException("저장된 AI 해설을 읽을 수 없습니다.", exception);
        }
    }

    private void validate(ChessExplanationResult result) {
        if (result == null
                || isBlank(result.summary())
                || result.summary().length() > 500
                || result.whyBest() == null
                || result.whyBest().isEmpty()
                || result.whyBest().size() > 4
                || result.whyBest().stream().anyMatch(value ->
                        isBlank(value) || value.length() > 300)
                || isBlank(result.mainLine())
                || result.mainLine().length() > 800
                || result.concepts() == null
                || result.concepts().isEmpty()
                || result.concepts().size() > 6
                || result.concepts().stream().anyMatch(value ->
                        isBlank(value) || value.length() > 100)
                || isBlank(result.difficulty())
                || !DIFFICULTIES.contains(result.difficulty())) {
            throw new IllegalStateException("AI 해설 응답 형식이 올바르지 않습니다.");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
