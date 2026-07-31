package com.deepchess.service_server.ai;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ChessExplanationProviderRegistry {

    private final ChessExplanationProvider selectedProvider;

    public ChessExplanationProviderRegistry(
            List<ChessExplanationProvider> providers,
            @Value("${deepchess.ai.provider:mock}") String providerName) {
        selectedProvider = providers.stream()
                .filter(provider -> provider.providerName().equalsIgnoreCase(providerName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "지원하지 않는 AI 해설 Provider입니다: " + providerName));
    }

    public ChessExplanationProvider selectedProvider() {
        return selectedProvider;
    }
}
