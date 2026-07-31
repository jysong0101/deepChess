package com.deepchess.service_server.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.deepchess.service_server.dto.response.ApiErrorResponse;
import com.deepchess.service_server.exception.AiFeatureDisabledException;
import com.deepchess.service_server.exception.AnalysisNotReadyException;
import com.deepchess.service_server.exception.ChessExplanationProviderException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(AnalysisNotReadyException.class)
    public ResponseEntity<ApiErrorResponse> handleAnalysisNotReady(
            AnalysisNotReadyException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiErrorResponse("ANALYSIS_NOT_READY", exception.getMessage()));
    }

    @ExceptionHandler(AiFeatureDisabledException.class)
    public ResponseEntity<ApiErrorResponse> handleAiDisabled(
            AiFeatureDisabledException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiErrorResponse("AI_DISABLED", exception.getMessage()));
    }

    @ExceptionHandler(ChessExplanationProviderException.class)
    public ResponseEntity<ApiErrorResponse> handleProviderError(
            ChessExplanationProviderException exception) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(new ApiErrorResponse(exception.code(), exception.getMessage()));
    }
}
