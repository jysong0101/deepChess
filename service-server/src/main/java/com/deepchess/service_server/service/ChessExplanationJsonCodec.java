package com.deepchess.service_server.service;

import org.springframework.stereotype.Component;

import com.deepchess.service_server.ai.ChessExplanationResult;
import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class ChessExplanationJsonCodec {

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
                || result.whyBest() == null
                || result.whyBest().isEmpty()
                || result.whyBest().stream().anyMatch(this::isBlank)
                || isBlank(result.mainLine())
                || result.concepts() == null
                || result.concepts().isEmpty()
                || result.concepts().stream().anyMatch(this::isBlank)
                || isBlank(result.difficulty())) {
            throw new IllegalStateException("AI 해설 응답 형식이 올바르지 않습니다.");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
