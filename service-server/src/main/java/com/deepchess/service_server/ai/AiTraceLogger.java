package com.deepchess.service_server.ai;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.deepchess.service_server.config.AiTraceProperties;

import jakarta.annotation.PostConstruct;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class AiTraceLogger {

    private static final Logger log = LoggerFactory.getLogger(AiTraceLogger.class);
    private static final ZoneId LOG_TIME_ZONE = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter FILE_TIME =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")
                    .withZone(LOG_TIME_ZONE);
    private static final DateTimeFormatter EVENT_TIME =
            DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(LOG_TIME_ZONE);
    private static final Pattern API_KEY =
            Pattern.compile("sk-[A-Za-z0-9_-]{8,}");
    private static final Pattern BEARER =
            Pattern.compile("(?i)Bearer\\s+[A-Za-z0-9._~+/-]+=*");

    private final AiTraceProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private Path logFile;

    @Autowired
    public AiTraceLogger(
            AiTraceProperties properties,
            ObjectMapper objectMapper) {
        this(properties, objectMapper, Clock.systemUTC());
    }

    AiTraceLogger(
            AiTraceProperties properties,
            ObjectMapper objectMapper,
            Clock clock) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @PostConstruct
    public void initialize() {
        if (!properties.enabled()) {
            return;
        }
        String directory = properties.directory();
        if (directory == null || directory.isBlank()) {
            log.warn("AI trace 로그 디렉터리가 비어 있어 추적 로그를 비활성화합니다.");
            return;
        }
        try {
            Path targetDirectory = Path.of(directory).normalize();
            Files.createDirectories(targetDirectory);
            logFile = targetDirectory.resolve(
                    "ai-" + FILE_TIME.format(clock.instant()) + ".jsonl");
            Files.createFile(logFile);
            write("boot_started", null, Map.of(
                    "logFile", logFile.toString(),
                    "contentLogging", properties.includeContent()));
            log.info("AI trace 로그를 기록합니다: {}", logFile);
        } catch (IOException | RuntimeException exception) {
            logFile = null;
            log.warn("AI trace 로그 파일을 만들 수 없습니다.", exception);
        }
    }

    public String newTraceId() {
        return UUID.randomUUID().toString();
    }

    public void write(
            String event,
            String traceId,
            Map<String, ?> details) {
        if (logFile == null) {
            return;
        }
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", EVENT_TIME.format(Instant.now(clock)));
        entry.put("event", event);
        if (traceId != null) {
            entry.put("traceId", traceId);
        }
        if (details != null) {
            entry.putAll(details);
        }
        try {
            append(sanitize(objectMapper.writeValueAsString(entry)));
        } catch (JacksonException exception) {
            log.warn("AI trace 이벤트를 JSON으로 변환할 수 없습니다: {}", event, exception);
        }
    }

    public void writeFailure(
            String event,
            String traceId,
            Throwable throwable,
            Map<String, ?> details) {
        Map<String, Object> failure = new LinkedHashMap<>();
        if (details != null) {
            failure.putAll(details);
        }
        failure.put("exceptionType", throwable.getClass().getName());
        failure.put("message", throwable.getMessage());
        failure.put("stackTrace", stackTrace(throwable));
        write(event, traceId, failure);
    }

    public boolean includeContent() {
        return properties.includeContent();
    }

    Path logFile() {
        return logFile;
    }

    private synchronized void append(String json) {
        try {
            Files.writeString(
                    logFile,
                    json + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.APPEND);
        } catch (IOException exception) {
            log.warn("AI trace 로그를 기록할 수 없습니다: {}", logFile, exception);
        }
    }

    private String sanitize(String value) {
        return BEARER.matcher(API_KEY.matcher(value)
                        .replaceAll("[REDACTED_OPENAI_API_KEY]"))
                .replaceAll("Bearer [REDACTED]");
    }

    private String stackTrace(Throwable throwable) {
        StringWriter buffer = new StringWriter();
        throwable.printStackTrace(new PrintWriter(buffer));
        return buffer.toString();
    }
}
