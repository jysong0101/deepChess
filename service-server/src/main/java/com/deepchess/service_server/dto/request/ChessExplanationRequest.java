package com.deepchess.service_server.dto.request;

public record ChessExplanationRequest(String level, String language) {

    public String levelOrDefault() {
        return level == null || level.isBlank() ? "beginner" : level.trim().toLowerCase();
    }

    public String languageOrDefault() {
        return language == null || language.isBlank() ? "ko" : language.trim().toLowerCase();
    }
}
