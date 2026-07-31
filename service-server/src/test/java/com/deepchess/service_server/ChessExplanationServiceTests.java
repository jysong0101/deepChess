package com.deepchess.service_server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.deepchess.service_server.ai.ChessExplanationPrompt;
import com.deepchess.service_server.ai.ChessExplanationProvider;
import com.deepchess.service_server.ai.ChessExplanationProviderRegistry;
import com.deepchess.service_server.ai.ChessExplanationResult;
import com.deepchess.service_server.dto.response.ChessExplanationResponse;
import com.deepchess.service_server.entity.Analysis;
import com.deepchess.service_server.entity.ChessExplanation;
import com.deepchess.service_server.entity.Game;
import com.deepchess.service_server.entity.Position;
import com.deepchess.service_server.entity.User;
import com.deepchess.service_server.repository.AnalysisRepository;
import com.deepchess.service_server.repository.ChessExplanationRepository;
import com.deepchess.service_server.service.AnalysisFingerprintService;
import com.deepchess.service_server.service.ChessExplanationJsonCodec;
import com.deepchess.service_server.service.ChessExplanationPromptBuilder;
import com.deepchess.service_server.service.ChessExplanationService;
import com.deepchess.service_server.service.GameAccessService;

import tools.jackson.databind.ObjectMapper;

class ChessExplanationServiceTests {

    @Test
    void simultaneousIdenticalRequestsCallProviderOnceAndLeaveOneRecord() throws Exception {
        GameAccessService gameAccessService = mock(GameAccessService.class);
        AnalysisRepository analysisRepository = mock(AnalysisRepository.class);
        ChessExplanationRepository explanationRepository =
                mock(ChessExplanationRepository.class);
        Position position = Position.builder()
                .game(Game.builder().isSaved(false).fenContent("initial").build())
                .fen("fen")
                .moveSan("e4")
                .build();
        Analysis analysis = Analysis.builder()
                .position(position)
                .depth(18)
                .engineScore("0.2")
                .bestMoveUci("e2e4")
                .analysisDetail("{\"pv\":[\"e4\"]}")
                .build();
        User user = User.builder()
                .email("cache@example.com")
                .googleUid("cache-user")
                .nickname("cache")
                .isProfileSet(true)
                .build();
        when(gameAccessService.requireOwnedGame(1L, user)).thenReturn(position.getGame());
        when(gameAccessService.requirePositionInGame(2L, 1L, user)).thenReturn(position);
        when(analysisRepository.findByPosition_PositionId(2L)).thenReturn(Optional.of(analysis));

        AtomicReference<ChessExplanation> stored = new AtomicReference<>();
        when(explanationRepository.findByPosition_PositionIdAndAnalysisFingerprint(
                org.mockito.ArgumentMatchers.eq(2L),
                org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(stored.get()));
        when(explanationRepository.saveAndFlush(
                org.mockito.ArgumentMatchers.any(ChessExplanation.class)))
                .thenAnswer(invocation -> {
                    ChessExplanation value = invocation.getArgument(0);
                    stored.set(value);
                    return value;
                });

        AtomicInteger providerCalls = new AtomicInteger();
        ChessExplanationProvider provider = new ChessExplanationProvider() {
            @Override
            public ChessExplanationResult explain(ChessExplanationPrompt prompt) {
                providerCalls.incrementAndGet();
                try {
                    Thread.sleep(50);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(exception);
                }
                return new ChessExplanationResult(
                        "요약",
                        List.of("이유"),
                        "수순",
                        List.of("개념"),
                        prompt.level());
            }

            @Override
            public String providerName() {
                return "mock";
            }

            @Override
            public String modelName() {
                return "mock-v1";
            }
        };
        ChessExplanationProviderRegistry registry =
                new ChessExplanationProviderRegistry(List.of(provider), "mock");
        ObjectMapper objectMapper = new ObjectMapper();
        ChessExplanationService service = new ChessExplanationService(
                gameAccessService,
                analysisRepository,
                new ChessExplanationPromptBuilder(),
                registry,
                explanationRepository,
                new AnalysisFingerprintService(objectMapper),
                new ChessExplanationJsonCodec(objectMapper),
                "v1");

        Callable<ChessExplanationResponse> request =
                () -> service.explain(user, 1L, 2L, "beginner", "ko");
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            var responses = executor.invokeAll(List.of(request, request));
            List<ChessExplanationResponse> values = List.of(
                    responses.get(0).get(),
                    responses.get(1).get());

            assertThat(values).extracting(ChessExplanationResponse::cached)
                    .containsExactlyInAnyOrder(false, true);
        } finally {
            executor.shutdownNow();
        }

        assertThat(providerCalls).hasValue(1);
        assertThat(stored.get()).isNotNull();
    }
}
