package com.deepchess.service_server.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "chess_explanations",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_explanation_position_fingerprint",
                columnNames = {"position_id", "analysis_fingerprint"}))
public class ChessExplanation extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "explanation_id")
    private Long explanationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "position_id", nullable = false)
    private Position position;

    @Column(nullable = false, length = 50)
    private String provider;

    @Column(name = "model_name", nullable = false, length = 100)
    private String modelName;

    @Column(name = "prompt_version", nullable = false, length = 50)
    private String promptVersion;

    @Column(nullable = false, length = 10)
    private String language;

    @Column(name = "explanation_level", nullable = false, length = 30)
    private String explanationLevel;

    @Column(name = "analysis_fingerprint", nullable = false, length = 64)
    private String analysisFingerprint;

    @Column(name = "explanation_json", nullable = false, columnDefinition = "TEXT")
    private String explanationJson;

    @Column(name = "input_tokens")
    private Long inputTokens;

    @Column(name = "cached_input_tokens")
    private Long cachedInputTokens;

    @Column(name = "output_tokens")
    private Long outputTokens;

    @Column(name = "reasoning_tokens")
    private Long reasoningTokens;

    @Column(name = "estimated_cost", precision = 19, scale = 8)
    private BigDecimal estimatedCost;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Builder
    public ChessExplanation(
            Position position,
            String provider,
            String modelName,
            String promptVersion,
            String language,
            String explanationLevel,
            String analysisFingerprint,
            String explanationJson,
            Long inputTokens,
            Long cachedInputTokens,
            Long outputTokens,
            Long reasoningTokens,
            BigDecimal estimatedCost,
            Long latencyMs) {
        this.position = position;
        this.provider = provider;
        this.modelName = modelName;
        this.promptVersion = promptVersion;
        this.language = language;
        this.explanationLevel = explanationLevel;
        this.analysisFingerprint = analysisFingerprint;
        this.explanationJson = explanationJson;
        this.inputTokens = inputTokens;
        this.cachedInputTokens = cachedInputTokens;
        this.outputTokens = outputTokens;
        this.reasoningTokens = reasoningTokens;
        this.estimatedCost = estimatedCost;
        this.latencyMs = latencyMs;
    }
}
