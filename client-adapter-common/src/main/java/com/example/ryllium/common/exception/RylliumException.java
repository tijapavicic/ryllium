package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Base exception for all Ryllium business exceptions.
 * 
 * <p>Carries an {@link ErrorCodes} enum value for type-safe error classification,
 * along with optional details for API responses.
 *
 * <p>All business exceptions should extend this class to ensure consistent
 * error handling and response formatting across services.
 */
public class RylliumException extends RuntimeException {

    private final ErrorCodes errorCode;
    private final List<String> details;

    /**
     * Creates an exception with the default message from the error code.
     */
    public RylliumException(ErrorCodes errorCode) {
        super(errorCode.getDefaultMessage());
        this.errorCode = errorCode;
        this.details = Collections.emptyList();
    }

    /**
     * Creates an exception with a custom message.
     */
    public RylliumException(ErrorCodes errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.details = Collections.emptyList();
    }

    /**
     * Creates an exception with a custom message and cause.
     */
    public RylliumException(ErrorCodes errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.details = Collections.emptyList();
    }

    /**
     * Creates an exception with a custom message and details list.
     */
    public RylliumException(ErrorCodes errorCode, String message, List<String> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details != null ? List.copyOf(details) : Collections.emptyList();
    }

    /**
     * Creates an exception with a custom message and variable details.
     */
    public RylliumException(ErrorCodes errorCode, String message, String... details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details != null ? Arrays.asList(details) : Collections.emptyList();
    }

    /**
     * Creates an exception wrapping another exception.
     */
    public RylliumException(ErrorCodes errorCode, Throwable cause) {
        super(cause.getMessage(), cause);
        this.errorCode = errorCode;
        this.details = Collections.emptyList();
    }

    public ErrorCodes getErrorCode() {
        return errorCode;
    }

    public String getErrorCodeName() {
        return errorCode.name();
    }

    public List<String> getDetails() {
        return details;
    }

    public int getHttpStatus() {
        return errorCode.getStatusCode();
    }

    /**
     * Extracts the root cause message from the exception chain.
     */
    public String getRootCauseMessage() {
        Throwable rootCause = this;
        while (rootCause.getCause() != null && rootCause.getCause() != rootCause) {
            rootCause = rootCause.getCause();
        }
        return rootCause.getMessage();
    }
}
