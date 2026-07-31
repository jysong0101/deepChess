package com.deepchess.service_server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "deepchess.ai.trace")
public record AiTraceProperties(
        boolean enabled,
        String directory,
        boolean includeContent) {
}
