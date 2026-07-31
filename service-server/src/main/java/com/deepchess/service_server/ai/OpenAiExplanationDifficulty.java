package com.deepchess.service_server.ai;

@SuppressWarnings("java:S115")
public enum OpenAiExplanationDifficulty {

    beginner,
    intermediate,
    advanced;

    public String value() {
        return name();
    }
}
