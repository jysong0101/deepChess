package com.deepchess.service_server.ai;

import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class MockChessExplanationProvider implements ChessExplanationProvider {

    @Override
    public ChessExplanationResult explain(ChessExplanationPrompt prompt) {
        return new ChessExplanationResult(
                "현재 포지션에서 백은 중앙 통제와 기물 활동성을 동시에 개선합니다.",
                List.of(
                        "상대 기물의 활동 범위를 제한합니다.",
                        "다음 수에 더 강한 전술적 위협을 준비합니다."),
                "최선의 대응이 이어져도 백은 주도권을 유지합니다.",
                List.of("중앙 통제", "기물 활동성"),
                prompt.level());
    }

    @Override
    public String providerName() {
        return "mock";
    }

    @Override
    public String modelName() {
        return "mock-v1";
    }
}
