package com.deepchess.service_server.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;

import org.springframework.stereotype.Component;

import com.deepchess.service_server.entity.Analysis;
import com.deepchess.service_server.entity.Position;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class AnalysisFingerprintService {

    private final ObjectMapper objectMapper;

    public String create(
            Position position,
            Analysis analysis,
            String provider,
            String modelName,
            String promptVersion,
            String language,
            String explanationLevel) {
        String canonicalInput = String.join("\n",
                normalizeWhitespace(position.getFen()),
                normalize(analysis.getEngineScore()),
                normalize(analysis.getBestMoveUci()),
                canonicalizeAnalysisDetail(analysis.getAnalysisDetail()),
                String.valueOf(analysis.getDepth()),
                normalize(provider),
                normalize(modelName),
                normalize(promptVersion),
                normalize(language),
                normalize(explanationLevel));
        return sha256(canonicalInput);
    }

    private String canonicalizeAnalysisDetail(String analysisDetail) {
        if (analysisDetail == null || analysisDetail.isBlank()) {
            return "";
        }
        try {
            return canonicalJson(objectMapper.readTree(analysisDetail));
        } catch (JacksonException exception) {
            return normalizeWhitespace(analysisDetail);
        }
    }

    private String canonicalJson(JsonNode node) throws JacksonException {
        if (node.isObject()) {
            List<String> fieldNames = new ArrayList<>();
            fieldNames.addAll(node.propertyNames());
            fieldNames.sort(Comparator.naturalOrder());
            List<String> fields = new ArrayList<>();
            for (String fieldName : fieldNames) {
                fields.add(objectMapper.writeValueAsString(fieldName)
                        + ":" + canonicalJson(node.get(fieldName)));
            }
            return "{" + String.join(",", fields) + "}";
        }
        if (node.isArray()) {
            List<String> values = new ArrayList<>();
            for (JsonNode value : node) {
                values.add(canonicalJson(value));
            }
            return "[" + String.join(",", values) + "]";
        }
        return objectMapper.writeValueAsString(node);
    }

    private String normalizeWhitespace(String value) {
        return normalize(value).replaceAll("\\s+", " ");
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", exception);
        }
    }
}
