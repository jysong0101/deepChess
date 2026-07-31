package com.deepchess.service_server.service;

import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.deepchess.service_server.ai.ChessExplanationPrompt;
import com.deepchess.service_server.ai.ChessExplanationProvider;
import com.deepchess.service_server.ai.ChessExplanationProviderRegistry;
import com.deepchess.service_server.ai.ChessExplanationResult;
import com.deepchess.service_server.dto.response.ChessExplanationResponse;
import com.deepchess.service_server.entity.Analysis;
import com.deepchess.service_server.entity.Position;
import com.deepchess.service_server.entity.User;
import com.deepchess.service_server.exception.AnalysisNotReadyException;
import com.deepchess.service_server.repository.AnalysisRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChessExplanationService {

    private static final Set<String> SUPPORTED_LEVELS =
            Set.of("beginner", "intermediate", "advanced");
    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("ko", "en");

    private final GameAccessService gameAccessService;
    private final AnalysisRepository analysisRepository;
    private final ChessExplanationPromptBuilder promptBuilder;
    private final ChessExplanationProviderRegistry providerRegistry;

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

        ChessExplanationPrompt prompt =
                promptBuilder.build(gameId, position, analysis, level, language);
        ChessExplanationProvider provider = providerRegistry.selectedProvider();
        ChessExplanationResult result = provider.explain(prompt);
        return ChessExplanationResponse.from(result);
    }

    private void validateOption(String value, Set<String> supported, String label) {
        if (!supported.contains(value)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "지원하지 않는 " + label + "입니다.");
        }
    }
}
