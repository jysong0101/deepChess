package com.deepchess.service_server;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.deepchess.service_server.config.AiExplanationProperties;
import com.deepchess.service_server.config.OpenAiClientConfiguration;

class OpenAiClientConfigurationTests {

    @Test
    void openAiConfigurationRejectsMissingApiKey() {
        AiExplanationProperties properties = new AiExplanationProperties(
                true,
                "openai",
                "gpt-5-mini",
                "v1",
                250,
                "low",
                30);

        assertThatThrownBy(() ->
                new OpenAiClientConfiguration().openAIClient(properties, " "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OPENAI_API_KEY");
    }

    @Test
    void openAiConfigurationRejectsBlankModelBeforeCreatingClient() {
        AiExplanationProperties properties = new AiExplanationProperties(
                true,
                "openai",
                " ",
                "v1",
                250,
                "low",
                30);

        assertThatThrownBy(() ->
                new OpenAiClientConfiguration().openAIClient(properties, "test-key"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DEEPCHESS_AI_MODEL");
    }
}
