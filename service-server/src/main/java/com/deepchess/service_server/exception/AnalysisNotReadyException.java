package com.deepchess.service_server.exception;

public class AnalysisNotReadyException extends RuntimeException {

    public AnalysisNotReadyException() {
        super("Stockfish 분석이 완료된 후 AI 해설을 요청할 수 있습니다.");
    }
}
