package com.example.ryllium.persister.config;

import com.example.ryllium.common.dto.ErrorCodes;
import com.example.ryllium.common.dto.ErrorResponse;
import com.example.ryllium.common.exception.BaseExceptionHandler;
import com.example.ryllium.common.exception.PersistenceException;
import com.example.ryllium.common.exception.RylliumException;
import com.mongodb.MongoException;
import com.mongodb.MongoWriteException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.ConnectException;

/**
 * Global exception handler for the Data Persister service.
 * 
 * <p>Extends {@link BaseExceptionHandler} for common exception handling
 * and adds MongoDB-specific handlers.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends BaseExceptionHandler {

    private static final String SERVICE_NAME = "Data Persister";

    @ExceptionHandler(RylliumException.class)
    public ResponseEntity<ErrorResponse> handleRylliumException(
            RylliumException ex, HttpServletRequest request) {
        return super.handleRylliumException(ex, request);
    }

    /**
     * Handle MongoDB duplicate key exceptions.
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateKey(
            DuplicateKeyException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.warn("[{}] Duplicate key error: {}", traceId, ex.getMessage());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.DUPLICATE_RECORD)
                .message("Record with this key already exists")
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    /**
     * Handle MongoDB write exceptions.
     */
    @ExceptionHandler(MongoWriteException.class)
    public ResponseEntity<ErrorResponse> handleMongoWriteException(
            MongoWriteException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.error("[{}] MongoDB write error: code={} message={}", 
                traceId, ex.getCode(), ex.getMessage(), ex);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.PERSISTENCE_FAILED)
                .message("Failed to write to database: " + ex.getMessage())
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    /**
     * Handle generic MongoDB exceptions.
     */
    @ExceptionHandler(MongoException.class)
    public ResponseEntity<ErrorResponse> handleMongoException(
            MongoException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.error("[{}] MongoDB error: code={} message={}", 
                traceId, ex.getCode(), ex.getMessage(), ex);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.PERSISTENCE_FAILED)
                .message("Database operation failed: " + ex.getMessage())
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    /**
     * Handle Spring Data access exceptions.
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorResponse> handleDataAccessException(
            DataAccessException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        String rootCause = getRootCauseMessage(ex);
        log.error("[{}] Data access error: {}", traceId, rootCause, ex);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.PERSISTENCE_FAILED)
                .message("Database error: " + rootCause)
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @ExceptionHandler(ConnectException.class)
    public ResponseEntity<ErrorResponse> handleConnectException(
            ConnectException ex, HttpServletRequest request) {
        return super.handleConnectException(ex, request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        return super.handleValidationException(ex, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {
        return super.handleConstraintViolation(ex, request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException ex, HttpServletRequest request) {
        return super.handleMissingParameter(ex, request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return super.handleTypeMismatch(ex, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleMessageNotReadable(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        return super.handleMessageNotReadable(ex, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(
            Exception ex, HttpServletRequest request) {
        return super.handleGenericException(ex, request, SERVICE_NAME);
    }
}
