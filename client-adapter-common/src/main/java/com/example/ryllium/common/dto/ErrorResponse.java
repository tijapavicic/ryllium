package com.example.ryllium.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Standard error response DTO returned by all Ryllium services.
 * Designed for consistent API responses and frontend consumption.
 *
 * <p>Uses a builder pattern for flexible construction while maintaining immutability.
 *
 * @param errorCode   Machine-readable error code (maps to {@link ErrorCodes} enum)
 * @param message     Human-readable error message
 * @param details     Optional list of detailed validation/error messages
 * @param path        The request path that caused the error
 * @param timestamp   When the error occurred
 * @param traceId     Correlation ID for distributed tracing across services
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        String errorCode,
        String message,
        List<String> details,
        String path,
        Instant timestamp,
        String traceId
) {
    /**
     * Builder for constructing ErrorResponse instances.
     */
    public static class Builder {
        private String errorCode;
        private String message;
        private List<String> details;
        private String path;
        private Instant timestamp = Instant.now();
        private String traceId;

        public Builder errorCode(ErrorCodes code) {
            this.errorCode = code.name();
            if (this.message == null) {
                this.message = code.getDefaultMessage();
            }
            return this;
        }

        public Builder errorCode(String code) {
            this.errorCode = code;
            return this;
        }

        public Builder message(String message) {
            this.message = message;
            return this;
        }

        public Builder details(List<String> details) {
            this.details = details;
            return this;
        }

        public Builder path(String path) {
            this.path = path;
            return this;
        }

        public Builder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        public Builder traceId(String traceId) {
            this.traceId = traceId;
            return this;
        }

        public Builder generateTraceId() {
            this.traceId = UUID.randomUUID().toString().substring(0, 8);
            return this;
        }

        public ErrorResponse build() {
            return new ErrorResponse(errorCode, message, details, path, timestamp, traceId);
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Quick factory method for simple errors.
     */
    public static ErrorResponse of(ErrorCodes code, String path) {
        return builder()
                .errorCode(code)
                .path(path)
                .build();
    }

    /**
     * Factory method with custom message.
     */
    public static ErrorResponse of(ErrorCodes code, String message, String path) {
        return builder()
                .errorCode(code)
                .message(message)
                .path(path)
                .build();
    }

    /**
     * Factory method with details list.
     */
    public static ErrorResponse of(ErrorCodes code, String message, List<String> details, String path) {
        return builder()
                .errorCode(code)
                .message(message)
                .details(details)
                .path(path)
                .build();
    }

    // Legacy factory methods for backward compatibility
    public static ErrorResponse of(String errorCode, String message, String path) {
        return builder()
                .errorCode(errorCode)
                .message(message)
                .path(path)
                .build();
    }

    public static ErrorResponse of(String errorCode, String message, List<String> details, String path) {
        return builder()
                .errorCode(errorCode)
                .message(message)
                .details(details)
                .path(path)
                .build();
    }
}

