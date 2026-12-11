package com.manager.events_api.infra.exceptions;

import org.springframework.http.HttpStatus;

public class BusinessException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public BusinessException(String message, HttpStatus status) {
        this(message, status, codeFrom(message));
    }

    public BusinessException(String message, HttpStatus status, String code) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public BusinessException(String message) {
        this(message, HttpStatus.BAD_REQUEST, codeFrom(message));
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() { return code; }

    private static String codeFrom(String message) {
        String code = message == null ? "BUSINESS_ERROR" : message.trim()
                .replaceAll("([a-z0-9])([A-Z])", "$1_$2")
                .replaceAll("[^A-Za-z0-9]+", "_")
                .replaceAll("^_+|_+$", "").toUpperCase(java.util.Locale.ROOT);
        return code.isBlank() ? "BUSINESS_ERROR" : code;
    }
}
