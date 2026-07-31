package com.deepchess.service_server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "deepchess.ai")
public record AiExplanationProperties(
        boolean enabled,
        String provider,
        String model,
        String promptVersion,
        int maxOutputTokens,
        String reasoningEffort,
        int timeoutSeconds) {
}
