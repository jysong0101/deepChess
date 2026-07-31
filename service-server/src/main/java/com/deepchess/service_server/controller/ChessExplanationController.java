package com.deepchess.service_server.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.deepchess.service_server.dto.request.ChessExplanationRequest;
import com.deepchess.service_server.dto.response.ChessExplanationResponse;
import com.deepchess.service_server.entity.User;
import com.deepchess.service_server.service.ChessExplanationService;
import com.deepchess.service_server.service.CurrentUserService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class ChessExplanationController {

    private final CurrentUserService currentUserService;
    private final ChessExplanationService chessExplanationService;

    @PostMapping("/api/games/{gameId}/positions/{positionId}/explanation")
    public ChessExplanationResponse explain(
            @AuthenticationPrincipal OAuth2User oAuth2User,
            @PathVariable Long gameId,
            @PathVariable Long positionId,
            @RequestBody(required = false) ChessExplanationRequest request) {
        User user = currentUserService.requireCurrentUser(oAuth2User);
        ChessExplanationRequest normalizedRequest =
                request == null ? new ChessExplanationRequest(null, null) : request;
        return chessExplanationService.explain(
                user,
                gameId,
                positionId,
                normalizedRequest.levelOrDefault(),
                normalizedRequest.languageOrDefault());
    }
}
