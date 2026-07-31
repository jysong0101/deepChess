package com.deepchess.service_server.ai;

public interface ChessExplanationProvider {

    ChessExplanationResult explain(ChessExplanationPrompt prompt);

    String providerName();

    String modelName();
}
