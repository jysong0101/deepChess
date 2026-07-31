package com.deepchess.service_server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.deepchess.service_server.ai.ChessExplanationResult;
import com.deepchess.service_server.service.ChessExplanationJsonCodec;

import tools.jackson.databind.ObjectMapper;

class ChessExplanationJsonCodecTests {

    private final ChessExplanationJsonCodec codec =
            new ChessExplanationJsonCodec(new ObjectMapper());

    @Test
    void structuredResultRoundTripsThroughStoredJson() {
        ChessExplanationResult result = result();

        assertThat(codec.deserialize(codec.serialize(result))).isEqualTo(result);
    }

    @Test
    void incompleteProviderResultIsRejectedBeforeStorage() {
        ChessExplanationResult invalid =
                new ChessExplanationResult("", List.of(), "", List.of(), "beginner");

        assertThatThrownBy(() -> codec.serialize(invalid))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("형식");
    }

    @Test
    void malformedJsonAndMissingRequiredFieldsAreRejected() {
        assertThatThrownBy(() -> codec.deserialize("{not-json"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("읽을 수 없습니다");
        assertThatThrownBy(() -> codec.deserialize("""
                {"summary":"요약","difficulty":"beginner"}
                """))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("형식");
    }

    @Test
    void excessiveListsLongStringsAndUnknownDifficultyAreRejected() {
        assertInvalid(new ChessExplanationResult(
                "요약",
                List.of("1", "2", "3", "4", "5"),
                "수순",
                List.of("개념"),
                "beginner"));
        assertInvalid(new ChessExplanationResult(
                "가".repeat(501),
                List.of("이유"),
                "수순",
                List.of("개념"),
                "beginner"));
        assertInvalid(new ChessExplanationResult(
                "요약",
                List.of("이유"),
                "수순",
                List.of("개념"),
                "expert"));
    }

    private void assertInvalid(ChessExplanationResult result) {
        assertThatThrownBy(() -> codec.serialize(result))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("형식");
    }

    private ChessExplanationResult result() {
        return new ChessExplanationResult(
                "요약",
                List.of("이유"),
                "예상 수순",
                List.of("중앙 통제"),
                "beginner");
    }
}
