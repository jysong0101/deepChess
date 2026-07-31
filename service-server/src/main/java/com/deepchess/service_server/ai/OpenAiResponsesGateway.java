package com.deepchess.service_server.ai;

public interface OpenAiResponsesGateway {

    OpenAiExplanationResponse createExplanation(ChessExplanationPrompt prompt);
}
