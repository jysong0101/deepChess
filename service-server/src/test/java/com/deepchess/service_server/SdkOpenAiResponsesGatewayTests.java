package com.deepchess.service_server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.deepchess.service_server.ai.ChessExplanationPrompt;
import com.deepchess.service_server.ai.AiTraceLogger;
import com.deepchess.service_server.ai.OpenAiExplanationOutput;
import com.deepchess.service_server.ai.OpenAiExplanationDifficulty;
import com.deepchess.service_server.ai.OpenAiExplanationResponse;
import com.deepchess.service_server.ai.SdkOpenAiResponsesGateway;
import com.deepchess.service_server.config.AiExplanationProperties;
import com.deepchess.service_server.config.AiTraceProperties;
import com.openai.client.OpenAIClient;
import com.openai.models.responses.ResponseUsage;
import com.openai.models.responses.StructuredResponse;
import com.openai.models.responses.StructuredResponseCreateParams;
import com.openai.models.responses.StructuredResponseOutputItem;
import com.openai.models.responses.StructuredResponseOutputMessage;
import com.openai.services.blocking.ResponseService;

import tools.jackson.databind.ObjectMapper;

class SdkOpenAiResponsesGatewayTests {

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void sendsConfiguredModelAndParsesStructuredOutputAndUsage() {
        OpenAIClient client = mock(OpenAIClient.class);
        ResponseService responseService = mock(ResponseService.class);
        when(client.responses()).thenReturn(responseService);

        StructuredResponse<OpenAiExplanationOutput> response = mock(StructuredResponse.class);
        StructuredResponseOutputItem<OpenAiExplanationOutput> item =
                mock(StructuredResponseOutputItem.class);
        StructuredResponseOutputMessage<OpenAiExplanationOutput> message =
                mock(StructuredResponseOutputMessage.class);
        StructuredResponseOutputMessage.Content<OpenAiExplanationOutput> content =
                mock(StructuredResponseOutputMessage.Content.class);
        OpenAiExplanationOutput output = output();
        when(content.outputText()).thenReturn(Optional.of(output));
        when(message.content()).thenReturn(List.of(content));
        when(item.message()).thenReturn(Optional.of(message));
        when(response.output()).thenReturn(List.of(item));

        ResponseUsage usage = mock(ResponseUsage.class);
        ResponseUsage.InputTokensDetails inputDetails =
                mock(ResponseUsage.InputTokensDetails.class);
        ResponseUsage.OutputTokensDetails outputDetails =
                mock(ResponseUsage.OutputTokensDetails.class);
        when(usage.inputTokens()).thenReturn(100L);
        when(inputDetails.cachedTokens()).thenReturn(25L);
        when(usage.inputTokensDetails()).thenReturn(inputDetails);
        when(usage.outputTokens()).thenReturn(50L);
        when(outputDetails.reasoningTokens()).thenReturn(15L);
        when(usage.outputTokensDetails()).thenReturn(outputDetails);
        when(response.usage()).thenReturn(Optional.of(usage));
        when(responseService.create(any(StructuredResponseCreateParams.class)))
                .thenReturn(response);

        SdkOpenAiResponsesGateway gateway = new SdkOpenAiResponsesGateway(
                client,
                properties("another-openai-model"),
                disabledTraceLogger());
        OpenAiExplanationResponse result = gateway.createExplanation(prompt());

        ArgumentCaptor<StructuredResponseCreateParams> captor =
                ArgumentCaptor.forClass(StructuredResponseCreateParams.class);
        verify(responseService).create(captor.capture());
        var rawParams = captor.getValue().rawParams();
        assertThat(rawParams.model().orElseThrow().asString())
                .isEqualTo("another-openai-model");
        assertThat(rawParams.maxOutputTokens()).contains(250L);
        assertThat(rawParams.reasoning().orElseThrow().effort().orElseThrow().asString())
                .isEqualTo("low");
        assertThat(rawParams.store()).contains(false);
        assertThat(rawParams.instructions()).contains("instructions");
        assertThat(rawParams.text().orElseThrow().toString())
                .contains("beginner", "intermediate", "advanced");
        assertThat(result.output()).isSameAs(output);
        assertThat(result.inputTokens()).isEqualTo(100L);
        assertThat(result.cachedInputTokens()).isEqualTo(25L);
        assertThat(result.outputTokens()).isEqualTo(50L);
        assertThat(result.reasoningTokens()).isEqualTo(15L);
        assertThat(result.latencyMs()).isNotNegative();
    }

    private AiTraceLogger disabledTraceLogger() {
        return new AiTraceLogger(
                new AiTraceProperties(false, "logs/ai", true),
                new ObjectMapper());
    }

    private AiExplanationProperties properties(String model) {
        return new AiExplanationProperties(
                true,
                "openai",
                model,
                "v1",
                250,
                "low",
                30);
    }

    private OpenAiExplanationOutput output() {
        OpenAiExplanationOutput output = new OpenAiExplanationOutput();
        output.summary = "요약";
        output.whyBest = List.of("이유");
        output.mainLine = "수순";
        output.concepts = List.of("개념");
        output.difficulty = OpenAiExplanationDifficulty.beginner;
        return output;
    }

    private ChessExplanationPrompt prompt() {
        return new ChessExplanationPrompt(
                1L,
                2L,
                "fen",
                "e4",
                "0.2",
                "e2e4",
                18,
                "{}",
                "beginner",
                "ko",
                "instructions",
                "{\"fen\":\"fen\"}");
    }
}
