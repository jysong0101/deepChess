package com.deepchess.service_server.exception;

public class ChessExplanationProviderException extends RuntimeException {

    private final String code;

    public ChessExplanationProviderException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
