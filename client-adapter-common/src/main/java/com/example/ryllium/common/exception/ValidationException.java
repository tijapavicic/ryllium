package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;

import java.util.List;

/**
 * Exception thrown when request validation fails.
 * Maps to HTTP 400.
 */
public class ValidationException extends RylliumException {

    public ValidationException(String message) {
        super(ErrorCodes.VALIDATION_FAILED, message);
    }

    public ValidationException(String message, List<String> validationErrors) {
        super(ErrorCodes.VALIDATION_FAILED, message, validationErrors);
    }

    public ValidationException(ErrorCodes errorCode, String message) {
        super(errorCode, message);
    }

    public ValidationException(ErrorCodes errorCode, String message, List<String> validationErrors) {
        super(errorCode, message, validationErrors);
    }

    /**
     * Factory method for missing parameter.
     */
    public static ValidationException missingParameter(String parameterName) {
        return new ValidationException(
                ErrorCodes.MISSING_PARAMETER,
                String.format("Required parameter '%s' is missing", parameterName)
        );
    }

    /**
     * Factory method for invalid parameter.
     */
    public static ValidationException invalidParameter(String parameterName, Object value) {
        return new ValidationException(
                ErrorCodes.INVALID_PARAMETER,
                String.format("Invalid value '%s' for parameter '%s'", value, parameterName)
        );
    }
}
