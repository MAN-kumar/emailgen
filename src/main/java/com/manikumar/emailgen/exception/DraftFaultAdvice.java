package com.manikumar.emailgen.exception;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientResponseException;

@RestControllerAdvice
public class DraftFaultAdvice {

    private static final Logger log = LoggerFactory.getLogger(DraftFaultAdvice.class);

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleBrokenJson() {
        return Map.of("error", "Invalid or missing JSON body");
    }

    @ExceptionHandler(RestClientResponseException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public Map<String, String> handleAiError(RestClientResponseException fault) {
        String providerBody = fault.getResponseBodyAsString();
        log.error("AI provider error HTTP {}: {}", fault.getStatusCode().value(), providerBody);
        return Map.of(
                "error", "AI provider returned HTTP " + fault.getStatusCode().value(),
                "detail", providerBody != null && !providerBody.isBlank() ? providerBody : "No details"
        );
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Map<String, String> handleConfigIssue(IllegalStateException fault) {
        return Map.of("error", fault.getMessage() != null ? fault.getMessage() : "Server error");
    }
}