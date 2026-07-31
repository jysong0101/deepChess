package com.deepchess.service_server.ai;

import java.util.List;

import org.springframework.stereotype.Component;

import com.deepchess.service_server.config.AiExplanationProperties;

@Component
public class ChessExplanationProviderRegistry {

    private final ChessExplanationProvider selectedProvider;

    public ChessExplanationProviderRegistry(
            List<ChessExplanationProvider> providers,
            AiExplanationProperties properties) {
        String providerName = properties.provider();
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
