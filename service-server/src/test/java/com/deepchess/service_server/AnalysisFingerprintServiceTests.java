package com.deepchess.service_server;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.deepchess.service_server.entity.Analysis;
import com.deepchess.service_server.entity.Position;
import com.deepchess.service_server.service.AnalysisFingerprintService;

import tools.jackson.databind.ObjectMapper;

class AnalysisFingerprintServiceTests {

    private final AnalysisFingerprintService fingerprintService =
            new AnalysisFingerprintService(new ObjectMapper());

    @Test
    void equivalentJsonAndWhitespaceProduceSameFingerprint() {
        Position firstPosition = position("fen   value");
        Position secondPosition = position(" fen value ");
        Analysis firstAnalysis = analysis("0.25", "e2e4", 18, """
                {"pv":["e4","e5"],"score":0.25}
                """);
        Analysis secondAnalysis = analysis(" 0.25 ", " e2e4 ", 18, """
                { "score": 0.25, "pv": [ "e4", "e5" ] }
                """);

        assertThat(fingerprint(firstPosition, firstAnalysis, "mock", "mock-v1", "v1"))
                .isEqualTo(fingerprint(
                        secondPosition,
                        secondAnalysis,
                        "mock",
                        "mock-v1",
                        "v1"));
    }

    @Test
    void stockfishProviderModelAndPromptChangesProduceDifferentFingerprints() {
        Position position = position("fen value");
        Analysis analysis = analysis("0.25", "e2e4", 18, "{\"pv\":[\"e4\"]}");
        String baseline = fingerprint(position, analysis, "mock", "mock-v1", "v1");

        assertThat(fingerprint(
                position,
                analysis("0.30", "e2e4", 18, "{\"pv\":[\"e4\"]}"),
                "mock",
                "mock-v1",
                "v1")).isNotEqualTo(baseline);
        assertThat(fingerprint(
                position,
                analysis("0.25", "e2e4", 20, "{\"pv\":[\"e4\"]}"),
                "mock",
                "mock-v1",
                "v1")).isNotEqualTo(baseline);
        assertThat(fingerprint(
                position,
                analysis("0.25", "e2e4", 18, "{\"pv\":[\"d4\"]}"),
                "mock",
                "mock-v1",
                "v1")).isNotEqualTo(baseline);
        assertThat(fingerprint(position, analysis, "openai", "mock-v1", "v1"))
                .isNotEqualTo(baseline);
        assertThat(fingerprint(position, analysis, "mock", "another-model", "v1"))
                .isNotEqualTo(baseline);
        assertThat(fingerprint(position, analysis, "mock", "mock-v1", "v2"))
                .isNotEqualTo(baseline);
        assertThat(fingerprintService.create(
                position,
                analysis,
                "mock",
                "mock-v1",
                "v1",
                "en",
                "beginner")).isNotEqualTo(baseline);
        assertThat(fingerprintService.create(
                position,
                analysis,
                "mock",
                "mock-v1",
                "v1",
                "ko",
                "advanced")).isNotEqualTo(baseline);
    }

    private String fingerprint(
            Position position,
            Analysis analysis,
            String provider,
            String model,
            String promptVersion) {
        return fingerprintService.create(
                position,
                analysis,
                provider,
                model,
                promptVersion,
                "ko",
                "beginner");
    }

    private Position position(String fen) {
        return Position.builder().fen(fen).moveSan("e4").build();
    }

    private Analysis analysis(
            String score,
            String bestMove,
            int depth,
            String detail) {
        return Analysis.builder()
                .position(position("fen"))
                .engineScore(score)
                .bestMoveUci(bestMove)
                .depth(depth)
                .analysisDetail(detail)
                .build();
    }
}
