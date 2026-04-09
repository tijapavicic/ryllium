package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;
import com.example.ryllium.common.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.ConnectException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Base exception handler with common exception handling logic.
 * 
 * <p>Services can extend this class and add their own specific handlers
 * while inheriting all common exception handling.
 *
 * <p>Features:
 * <ul>
 *   <li>Trace ID generation for distributed tracing</li>
 *   <li>Consistent error response format</li>
 *   <li>Root cause extraction for debugging</li>
 *   <li>Appropriate log levels for different error types</li>
 * </ul>
 */
@Slf4j
public abstract class BaseExceptionHandler {

    /**
     * Generates a short trace ID for error correlation.
     */
    protected String generateTraceId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    /**
     * Extracts the root cause message from an exception chain.
     */
    protected String getRootCauseMessage(Throwable ex) {
        Throwable rootCause = ex;
        while (rootCause.getCause() != null && rootCause.getCause() != rootCause) {
            rootCause = rootCause.getCause();
        }
        String message = rootCause.getMessage();
        if (message == null || message.isBlank()) {
            message = rootCause.getClass().getSimpleName();
        }
        // Truncate very long messages
        if (message.length() > 200) {
            message = message.substring(0, 200) + "...";
        }
        return message;
    }

    /**
     * Handle all Ryllium business exceptions.
     */
    protected ResponseEntity<ErrorResponse> handleRylliumException(
            RylliumException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.warn("[{}] Business exception: code={} message={}", 
                traceId, ex.getErrorCodeName(), ex.getMessage());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ex.getErrorCode())
                .message(ex.getMessage())
                .details(ex.getDetails().isEmpty() ? null : ex.getDetails())
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(ex.getHttpStatus()).body(response);
    }

    /**
     * Handle service communication exceptions (from Feign clients).
     */
    protected ResponseEntity<ErrorResponse> handleServiceCommunicationException(
            ServiceCommunicationException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.error("[{}] Service communication error: service={} downstream_status={} code={} message={}",
                traceId, ex.getDownstreamService(), ex.getDownstreamStatus(), 
                ex.getDownstreamErrorCode(), ex.getMessage());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ex.getErrorCode())
                .message(ex.getMessage())
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(ex.getHttpStatus()).body(response);
    }

    /**
     * Handle connection errors (service unavailable).
     */
    protected ResponseEntity<ErrorResponse> handleConnectException(
            ConnectException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.error("[{}] Connection error: {}", traceId, ex.getMessage());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.SERVICE_UNAVAILABLE)
                .message("Unable to connect to backend service. Please try again later.")
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    /**
     * Handle @Valid validation failures on request bodies.
     */
    protected ResponseEntity<ErrorResponse> handleValidationException(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        
        List<String> errors = ex.getBindingResult().getAllErrors().stream()
                .map(error -> {
                    if (error instanceof FieldError fe) {
                        return fe.getField() + ": " + fe.getDefaultMessage();
                    }
                    return error.getDefaultMessage();
                })
                .collect(Collectors.toList());
        
        String traceId = generateTraceId();
        log.warn("[{}] Validation failed: {}", traceId, errors);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.VALIDATION_FAILED)
                .message("Request validation failed")
                .details(errors)
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    /**
     * Handle constraint violations from @Validated method parameters.
     */
    protected ResponseEntity<ErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {
        
        List<String> errors = ex.getConstraintViolations().stream()
                .map(cv -> cv.getPropertyPath() + ": " + cv.getMessage())
                .collect(Collectors.toList());
        
        String traceId = generateTraceId();
        log.warn("[{}] Constraint violation: {}", traceId, errors);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.VALIDATION_FAILED)
                .message("Request parameter validation failed")
                .details(errors)
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    /**
     * Handle missing required request parameters.
     */
    protected ResponseEntity<ErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.warn("[{}] Missing parameter: {}", traceId, ex.getParameterName());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.MISSING_PARAMETER)
                .message(String.format("Required parameter '%s' is missing", ex.getParameterName()))
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    /**
     * Handle type mismatch in request parameters.
     */
    protected ResponseEntity<ErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.warn("[{}] Type mismatch: parameter={} value={}", traceId, ex.getName(), ex.getValue());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.INVALID_PARAMETER)
                .message(String.format("Invalid value '%s' for parameter '%s'", ex.getValue(), ex.getName()))
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    /**
     * Handle invalid JSON in request body.
     */
    protected ResponseEntity<ErrorResponse> handleMessageNotReadable(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.warn("[{}] Malformed request body: {}", traceId, getRootCauseMessage(ex));
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.VALIDATION_FAILED)
                .message("Malformed JSON in request body")
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    /**
     * Handle unsupported media type.
     */
    protected ResponseEntity<ErrorResponse> handleMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.warn("[{}] Unsupported media type: {}", traceId, ex.getContentType());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.VALIDATION_FAILED)
                .message("Content type '" + ex.getContentType() + "' is not supported")
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(response);
    }

    /**
     * Catch-all handler for unexpected exceptions.
     * Logs full stack trace and returns a safe error message.
     */
    protected ResponseEntity<ErrorResponse> handleGenericException(
            Exception ex, HttpServletRequest request, String serviceName) {
        
        String traceId = generateTraceId();
        String rootCause = getRootCauseMessage(ex);
        
        log.error("[{}] Unexpected error in {}: {} - {}", 
                traceId, serviceName, ex.getClass().getSimpleName(), rootCause, ex);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.INTERNAL_ERROR)
                .message(String.format("%s error: %s", serviceName, rootCause))
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}

