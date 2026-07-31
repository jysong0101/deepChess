package com.deepchess.service_server.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({
        AiExplanationProperties.class,
        AiTraceProperties.class
})
public class AiExplanationConfiguration {
}
