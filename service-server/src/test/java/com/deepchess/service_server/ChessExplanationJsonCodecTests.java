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

    private ChessExplanationResult result() {
        return new ChessExplanationResult(
                "요약",
                List.of("이유"),
                "예상 수순",
                List.of("중앙 통제"),
                "beginner");
    }
}
