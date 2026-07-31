package com.deepchess.service_server.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.deepchess.service_server.dto.response.ApiErrorResponse;
import com.deepchess.service_server.exception.AnalysisNotReadyException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(AnalysisNotReadyException.class)
    public ResponseEntity<ApiErrorResponse> handleAnalysisNotReady(
            AnalysisNotReadyException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiErrorResponse("ANALYSIS_NOT_READY", exception.getMessage()));
    }
}
