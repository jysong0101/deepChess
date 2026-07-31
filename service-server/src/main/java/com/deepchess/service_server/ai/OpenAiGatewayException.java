package com.deepchess.service_server.ai;

public class OpenAiGatewayException extends RuntimeException {

    public enum Kind {
        RATE_LIMIT,
        SERVER,
        NETWORK,
        TIMEOUT,
        INVALID_RESPONSE
    }

    private final Kind kind;

    public OpenAiGatewayException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public OpenAiGatewayException(Kind kind, String message) {
        this(kind, message, null);
    }

    public Kind kind() {
        return kind;
    }
}
