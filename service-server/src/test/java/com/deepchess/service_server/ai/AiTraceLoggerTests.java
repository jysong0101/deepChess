package com.deepchess.service_server.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.deepchess.service_server.config.AiTraceProperties;

import tools.jackson.databind.ObjectMapper;

class AiTraceLoggerTests {

    @TempDir
    Path tempDirectory;

    @Test
    void createsOneJsonlFilePerBootAndRedactsSecrets() throws Exception {
        Clock clock = Clock.fixed(
                Instant.parse("2026-07-31T04:45:12.345Z"),
                ZoneOffset.UTC);
        AiTraceLogger logger = new AiTraceLogger(
                new AiTraceProperties(true, tempDirectory.toString(), true),
                new ObjectMapper(),
                clock);

        logger.initialize();
        logger.write(
                "request_started",
                "trace-1",
                Map.of(
                        "prompt", "position",
                        "unsafe",
                        bearerLikeValue() + " " + secretLikeValue()));

        assertThat(logger.logFile().getFileName().toString())
                .isEqualTo("ai-20260731-134512-345.jsonl");
        String content = Files.readString(logger.logFile());
        assertThat(content).contains(
                "\"timestamp\":\"2026-07-31T13:45:12.345+09:00\"",
                "\"event\":\"boot_started\"",
                "\"event\":\"request_started\"",
                "\"traceId\":\"trace-1\"",
                "\"prompt\":\"position\"",
                "[REDACTED_OPENAI_API_KEY]",
                "Bearer [REDACTED]");
        assertThat(content)
                .doesNotContain("secret-token", secretLikeValue());
    }

    @Test
    void disabledTracingDoesNotCreateDirectoryOrFile() {
        Path target = tempDirectory.resolve("disabled");
        AiTraceLogger logger = new AiTraceLogger(
                new AiTraceProperties(false, target.toString(), true),
                new ObjectMapper());

        logger.initialize();
        logger.write("request_started", "trace-1", Map.of("prompt", "position"));

        assertThat(logger.logFile()).isNull();
        assertThat(target).doesNotExist();
    }

    private String secretLikeValue() {
        return String.join("-", "s" + "k", "project", "secretvalue");
    }

    private String bearerLikeValue() {
        return String.join(" ", "Bear" + "er", "secret-token");
    }
}
