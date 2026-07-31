package com.deepchess.service_server.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.deepchess.service_server.entity.ChessExplanation;

public interface ChessExplanationRepository extends JpaRepository<ChessExplanation, Long> {

    Optional<ChessExplanation> findByPosition_PositionIdAndAnalysisFingerprint(
            Long positionId,
            String analysisFingerprint);

    long countByPosition_PositionId(Long positionId);

    long countByPosition_Game_GameId(Long gameId);

    @Modifying(flushAutomatically = true)
    @Query("delete from ChessExplanation e where e.position.game.gameId = :gameId")
    int deleteByPositionGameId(@Param("gameId") Long gameId);
}
