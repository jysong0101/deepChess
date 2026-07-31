package com.deepchess.service_server;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.OAuth2LoginRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.deepchess.service_server.ai.ChessExplanationPrompt;
import com.deepchess.service_server.ai.ChessExplanationProvider;
import com.deepchess.service_server.ai.ChessExplanationProviderRegistry;
import com.deepchess.service_server.ai.ChessExplanationResult;
import com.deepchess.service_server.ai.MockChessExplanationProvider;
import com.deepchess.service_server.config.AiExplanationProperties;
import com.deepchess.service_server.entity.Analysis;
import com.deepchess.service_server.entity.ChessExplanation;
import com.deepchess.service_server.entity.Game;
import com.deepchess.service_server.entity.Position;
import com.deepchess.service_server.entity.User;
import com.deepchess.service_server.repository.AnalysisRepository;
import com.deepchess.service_server.repository.ChessExplanationRepository;
import com.deepchess.service_server.repository.GameRepository;
import com.deepchess.service_server.repository.PositionRepository;
import com.deepchess.service_server.repository.UserRepository;
import com.deepchess.service_server.service.ChessEngineService;

import jakarta.persistence.EntityManager;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ChessExplanationIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private GameRepository gameRepository;

    @Autowired
    private PositionRepository positionRepository;

    @Autowired
    private AnalysisRepository analysisRepository;

    @Autowired
    private ChessExplanationRepository explanationRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private ChessEngineService chessEngineService;

    @MockitoSpyBean
    private MockChessExplanationProvider explanationProvider;

    private User owner;
    private User anotherUser;

    @BeforeEach
    void setUp() {
        owner = saveUser("explanation-owner");
        anotherUser = saveUser("explanation-other");
        clearInvocations(chessEngineService, explanationProvider);
    }

    @Test
    void ownerReceivesStructuredMockExplanationForAnalyzedPosition() throws Exception {
        Game game = saveGame(owner);
        Position position = savePosition(game, "e4");
        saveAnalysis(position);

        mockMvc.perform(explanationRequest(game, position, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary").isNotEmpty())
                .andExpect(jsonPath("$.whyBest").isArray())
                .andExpect(jsonPath("$.whyBest.length()").value(2))
                .andExpect(jsonPath("$.mainLine").isNotEmpty())
                .andExpect(jsonPath("$.concepts").isArray())
                .andExpect(jsonPath("$.difficulty").value("beginner"))
                .andExpect(jsonPath("$.cached").value(false));

        verify(chessEngineService, never()).analyzePosition(anyString(), anyInt());
    }

    @Test
    void firstRequestStoresProviderResultAndSecondRequestUsesCache() throws Exception {
        Game game = saveGame(owner);
        Position position = savePosition(game, "e4");
        saveAnalysis(position);

        mockMvc.perform(explanationRequest(game, position, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(false));
        mockMvc.perform(explanationRequest(game, position, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(true))
                .andExpect(jsonPath("$.summary").isNotEmpty());

        verify(explanationProvider, times(1)).explain(
                org.mockito.ArgumentMatchers.any(ChessExplanationPrompt.class));
        ChessExplanation saved = explanationRepository.findAll().get(0);
        org.assertj.core.api.Assertions.assertThat(saved.getProvider()).isEqualTo("mock");
        org.assertj.core.api.Assertions.assertThat(saved.getModelName()).isEqualTo("mock-v1");
        org.assertj.core.api.Assertions.assertThat(saved.getPromptVersion()).isEqualTo("v1");
        org.assertj.core.api.Assertions.assertThat(saved.getAnalysisFingerprint()).hasSize(64);
        org.assertj.core.api.Assertions.assertThat(saved.getExplanationJson()).contains("summary");
        org.assertj.core.api.Assertions.assertThat(saved.getInputTokens()).isNull();
        org.assertj.core.api.Assertions.assertThat(saved.getCachedInputTokens()).isNull();
        org.assertj.core.api.Assertions.assertThat(saved.getOutputTokens()).isNull();
        org.assertj.core.api.Assertions.assertThat(saved.getReasoningTokens()).isNull();
        org.assertj.core.api.Assertions.assertThat(saved.getEstimatedCost()).isNull();
        org.assertj.core.api.Assertions.assertThat(saved.getLatencyMs()).isNull();
    }

    @Test
    void explanationLevelCreatesSeparateCacheEntry() throws Exception {
        Game game = saveGame(owner);
        Position position = savePosition(game, "e4");
        saveAnalysis(position);

        mockMvc.perform(explanationRequest(game, position, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.difficulty").value("beginner"));
        mockMvc.perform(post(
                        "/api/games/{gameId}/positions/{positionId}/explanation",
                        game.getGameId(),
                        position.getPositionId())
                        .with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"level":"advanced","language":"ko"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.difficulty").value("advanced"))
                .andExpect(jsonPath("$.cached").value(false));

        org.assertj.core.api.Assertions.assertThat(
                explanationRepository.countByPosition_PositionId(position.getPositionId()))
                .isEqualTo(2);
        verify(explanationProvider, times(2)).explain(
                org.mockito.ArgumentMatchers.any(ChessExplanationPrompt.class));
    }

    @Test
    void changedStockfishAnalysisCreatesSeparateCacheEntry() throws Exception {
        Game game = saveGame(owner);
        Position position = savePosition(game, "e4");
        saveAnalysis(position);
        Long gameId = game.getGameId();
        Long positionId = position.getPositionId();

        mockMvc.perform(explanationRequest(game, position, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(false));

        entityManager.createNativeQuery("""
                        update analysis
                        set engine_score = :score, depth = :depth
                        where position_id = :positionId
                        """)
                .setParameter("score", "0.75")
                .setParameter("depth", 22)
                .setParameter("positionId", positionId)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post(
                        "/api/games/{gameId}/positions/{positionId}/explanation",
                        gameId,
                        positionId)
                        .with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"level":"beginner","language":"ko"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(false));

        org.assertj.core.api.Assertions.assertThat(
                explanationRepository.countByPosition_PositionId(positionId))
                .isEqualTo(2);
        verify(explanationProvider, times(2)).explain(
                org.mockito.ArgumentMatchers.any(ChessExplanationPrompt.class));
    }

    @Test
    void anonymousAndNonOwnerCannotRequestExplanation() throws Exception {
        Game game = saveGame(owner);
        Position position = savePosition(game, "e4");
        saveAnalysis(position);

        mockMvc.perform(post(
                        "/api/games/{gameId}/positions/{positionId}/explanation",
                        game.getGameId(),
                        position.getPositionId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(explanationRequest(game, position, anotherUser))
                .andExpect(status().isNotFound());

        verify(chessEngineService, never()).analyzePosition(anyString(), anyInt());
    }

    @Test
    void positionFromAnotherGameIsRejected() throws Exception {
        Game requestedGame = saveGame(owner);
        Game anotherGame = saveGame(owner);
        Position anotherPosition = savePosition(anotherGame, "d4");
        saveAnalysis(anotherPosition);

        mockMvc.perform(post(
                        "/api/games/{gameId}/positions/{positionId}/explanation",
                        requestedGame.getGameId(),
                        anotherPosition.getPositionId())
                        .with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"level":"beginner","language":"ko"}
                                """))
                .andExpect(status().isNotFound());

        verify(chessEngineService, never()).analyzePosition(anyString(), anyInt());
    }

    @Test
    void missingAnalysisReturnsStableConflictContract() throws Exception {
        Game game = saveGame(owner);
        Position position = savePosition(game, "e4");

        mockMvc.perform(explanationRequest(game, position, owner))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ANALYSIS_NOT_READY"))
                .andExpect(jsonPath("$.message").value(
                        "Stockfish 분석이 완료된 후 AI 해설을 요청할 수 있습니다."));

        verify(chessEngineService, never()).analyzePosition(anyString(), anyInt());
    }

    @Test
    void clientSuppliedChessAnalysisFieldsAreIgnored() throws Exception {
        Game game = saveGame(owner);
        Position position = savePosition(game, "e4");
        saveAnalysis(position);

        mockMvc.perform(post(
                        "/api/games/{gameId}/positions/{positionId}/explanation",
                        game.getGameId(),
                        position.getPositionId())
                        .with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "level":"beginner",
                                  "language":"ko",
                                  "fen":"client-fen",
                                  "engineScore":"99"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary").value(
                        "현재 포지션에서 백은 중앙 통제와 기물 활동성을 동시에 개선합니다."));

        verify(chessEngineService, never()).analyzePosition(anyString(), anyInt());
    }

    @Test
    void invalidExplanationOptionsAreRejected() throws Exception {
        Game game = saveGame(owner);
        Position position = savePosition(game, "e4");
        saveAnalysis(position);

        mockMvc.perform(post(
                        "/api/games/{gameId}/positions/{positionId}/explanation",
                        game.getGameId(),
                        position.getPositionId())
                        .with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"level":"expert","language":"ko"}
                                """))
                .andExpect(status().isBadRequest());

        verify(chessEngineService, never()).analyzePosition(anyString(), anyInt());
    }

    @Test
    void unknownProviderConfigurationFailsExplicitly() {
        ChessExplanationProvider provider = new ChessExplanationProvider() {
            @Override
            public ChessExplanationResult explain(ChessExplanationPrompt prompt) {
                return null;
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

        assertThatThrownBy(() ->
                new ChessExplanationProviderRegistry(
                        List.of(provider),
                        new AiExplanationProperties(
                                true,
                                "unknown",
                                "gpt-5-mini",
                                "v1",
                                250,
                                "low",
                                30)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unknown");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder explanationRequest(
            Game game,
            Position position,
            User user) {
        return post(
                "/api/games/{gameId}/positions/{positionId}/explanation",
                game.getGameId(),
                position.getPositionId())
                .with(as(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"level":"beginner","language":"ko"}
                        """);
    }

    private User saveUser(String suffix) {
        return userRepository.save(User.builder()
                .email(suffix + "@example.com")
                .googleUid("google-" + suffix)
                .nickname("user-" + suffix)
                .profileImage(null)
                .isProfileSet(true)
                .build());
    }

    private Game saveGame(User user) {
        return gameRepository.save(Game.builder()
                .user(user)
                .fenContent("initial-fen")
                .isSaved(false)
                .build());
    }

    private Position savePosition(Game game, String moveSan) {
        return positionRepository.save(Position.builder()
                .game(game)
                .fen("fen-" + moveSan)
                .moveSan(moveSan)
                .build());
    }

    private Analysis saveAnalysis(Position position) {
        return analysisRepository.save(Analysis.builder()
                .position(position)
                .depth(18)
                .engineScore("0.25")
                .bestMoveUci("e2e4")
                .analysisDetail("""
                        {"top_moves":[{"rank":1,"san":"e4","score":"0.25"}]}
                        """)
                .build());
    }

    private OAuth2LoginRequestPostProcessor as(User user) {
        return oauth2Login().attributes(attributes ->
                attributes.put("sub", user.getGoogleUid()));
    }
}
