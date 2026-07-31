package com.deepchess.service_server.exception;

public class AiFeatureDisabledException extends RuntimeException {

    public AiFeatureDisabledException() {
        super("AI 해설 기능이 비활성화되어 있습니다.");
    }
}
