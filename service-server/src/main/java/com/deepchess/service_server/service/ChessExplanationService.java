package com.deepchess.service_server.service;

import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.deepchess.service_server.ai.ChessExplanationPrompt;
import com.deepchess.service_server.ai.ChessExplanationProvider;
import com.deepchess.service_server.ai.ChessExplanationProviderRegistry;
import com.deepchess.service_server.ai.ChessExplanationResult;
import com.deepchess.service_server.dto.response.ChessExplanationResponse;
import com.deepchess.service_server.entity.Analysis;
import com.deepchess.service_server.entity.ChessExplanation;
import com.deepchess.service_server.entity.Position;
import com.deepchess.service_server.entity.User;
import com.deepchess.service_server.exception.AnalysisNotReadyException;
import com.deepchess.service_server.repository.AnalysisRepository;
import com.deepchess.service_server.repository.ChessExplanationRepository;

@Service
public class ChessExplanationService {

    private static final Set<String> SUPPORTED_LEVELS =
            Set.of("beginner", "intermediate", "advanced");
    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("ko", "en");
    private static final int LOCK_STRIPES = 64;

    private final GameAccessService gameAccessService;
    private final AnalysisRepository analysisRepository;
    private final ChessExplanationPromptBuilder promptBuilder;
    private final ChessExplanationProviderRegistry providerRegistry;
    private final ChessExplanationRepository explanationRepository;
    private final AnalysisFingerprintService fingerprintService;
    private final ChessExplanationJsonCodec jsonCodec;
    private final String promptVersion;
    private final Object[] cacheLocks = new Object[LOCK_STRIPES];

    public ChessExplanationService(
            GameAccessService gameAccessService,
            AnalysisRepository analysisRepository,
            ChessExplanationPromptBuilder promptBuilder,
            ChessExplanationProviderRegistry providerRegistry,
            ChessExplanationRepository explanationRepository,
            AnalysisFingerprintService fingerprintService,
            ChessExplanationJsonCodec jsonCodec,
            @Value("${deepchess.ai.prompt-version:v1}") String promptVersion) {
        this.gameAccessService = gameAccessService;
        this.analysisRepository = analysisRepository;
        this.promptBuilder = promptBuilder;
        this.providerRegistry = providerRegistry;
        this.explanationRepository = explanationRepository;
        this.fingerprintService = fingerprintService;
        this.jsonCodec = jsonCodec;
        this.promptVersion = promptVersion;
        for (int index = 0; index < cacheLocks.length; index += 1) {
            cacheLocks[index] = new Object();
        }
    }

    public ChessExplanationResponse explain(
            User user,
            Long gameId,
            Long positionId,
            String level,
            String language) {
        validateOption(level, SUPPORTED_LEVELS, "설명 수준");
        validateOption(language, SUPPORTED_LANGUAGES, "언어");

        gameAccessService.requireOwnedGame(gameId, user);
        Position position = gameAccessService.requirePositionInGame(positionId, gameId, user);
        Analysis analysis = analysisRepository.findByPosition_PositionId(positionId)
                .orElseThrow(AnalysisNotReadyException::new);

        ChessExplanationProvider provider = providerRegistry.selectedProvider();
        String fingerprint = fingerprintService.create(
                position,
                analysis,
                provider.providerName(),
                provider.modelName(),
                promptVersion,
                language,
                level);

        ChessExplanation cached = findCached(positionId, fingerprint);
        if (cached != null) {
            return cachedResponse(cached);
        }

        synchronized (cacheLock(fingerprint)) {
            cached = findCached(positionId, fingerprint);
            if (cached != null) {
                return cachedResponse(cached);
            }
            return generateAndSave(
                    gameId,
                    position,
                    analysis,
                    provider,
                    fingerprint,
                    level,
                    language);
        }
    }

    private ChessExplanationResponse generateAndSave(
            Long gameId,
            Position position,
            Analysis analysis,
            ChessExplanationProvider provider,
            String fingerprint,
            String level,
            String language) {
        ChessExplanationPrompt prompt =
                promptBuilder.build(gameId, position, analysis, level, language);
        ChessExplanationResult result = provider.explain(prompt);
        String explanationJson = jsonCodec.serialize(result);
        ChessExplanation explanation = ChessExplanation.builder()
                .position(position)
                .provider(provider.providerName())
                .modelName(provider.modelName())
                .promptVersion(promptVersion)
                .language(language)
                .explanationLevel(level)
                .analysisFingerprint(fingerprint)
                .explanationJson(explanationJson)
                .build();
        try {
            explanationRepository.saveAndFlush(explanation);
            return ChessExplanationResponse.from(result, false);
        } catch (DataIntegrityViolationException exception) {
            ChessExplanation concurrentlySaved =
                    findCached(position.getPositionId(), fingerprint);
            if (concurrentlySaved == null) {
                throw exception;
            }
            return cachedResponse(concurrentlySaved);
        }
    }

    private ChessExplanation findCached(Long positionId, String fingerprint) {
        return explanationRepository
                .findByPosition_PositionIdAndAnalysisFingerprint(positionId, fingerprint)
                .orElse(null);
    }

    private ChessExplanationResponse cachedResponse(ChessExplanation explanation) {
        return ChessExplanationResponse.from(
                jsonCodec.deserialize(explanation.getExplanationJson()),
                true);
    }

    private Object cacheLock(String fingerprint) {
        return cacheLocks[(fingerprint.hashCode() & Integer.MAX_VALUE) % LOCK_STRIPES];
    }

    private void validateOption(String value, Set<String> supported, String label) {
        if (!supported.contains(value)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "지원하지 않는 " + label + "입니다.");
        }
    }
}
