package com.example.ryllium.batch.config;

import com.example.ryllium.common.dto.ErrorCodes;
import com.example.ryllium.common.dto.ErrorResponse;
import com.example.ryllium.common.exception.BaseExceptionHandler;
import com.example.ryllium.common.exception.BatchJobException;
import com.example.ryllium.common.exception.RylliumException;
import com.example.ryllium.common.exception.ServiceCommunicationException;
import feign.FeignException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.JobExecutionException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.repository.JobRestartException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.io.IOException;
import java.net.ConnectException;
import java.nio.file.NoSuchFileException;

/**
 * Global exception handler for the Batch Processor service.
 * 
 * <p>Extends {@link BaseExceptionHandler} for common exception handling
 * and adds batch-specific handlers for Spring Batch and I/O exceptions.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends BaseExceptionHandler {

    private static final String SERVICE_NAME = "Batch Processor";

    @ExceptionHandler(RylliumException.class)
    public ResponseEntity<ErrorResponse> handleRylliumException(
            RylliumException ex, HttpServletRequest request) {
        return super.handleRylliumException(ex, request);
    }

    @ExceptionHandler(ServiceCommunicationException.class)
    public ResponseEntity<ErrorResponse> handleServiceCommunicationException(
            ServiceCommunicationException ex, HttpServletRequest request) {
        return super.handleServiceCommunicationException(ex, request);
    }

    /**
     * Handle Spring Batch job restart exceptions.
     */
    @ExceptionHandler(JobRestartException.class)
    public ResponseEntity<ErrorResponse> handleJobRestartException(
            JobRestartException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.warn("[{}] Job restart exception: {}", traceId, ex.getMessage());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.JOB_ALREADY_RUNNING)
                .message("This job cannot be restarted: " + ex.getMessage())
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    /**
     * Handle Spring Batch job already complete exceptions.
     */
    @ExceptionHandler(JobInstanceAlreadyCompleteException.class)
    public ResponseEntity<ErrorResponse> handleJobAlreadyComplete(
            JobInstanceAlreadyCompleteException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.warn("[{}] Job already complete: {}", traceId, ex.getMessage());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.JOB_ALREADY_RUNNING)
                .message("This job has already completed and cannot be restarted")
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    /**
     * Handle generic Spring Batch job execution exceptions.
     */
    @ExceptionHandler(JobExecutionException.class)
    public ResponseEntity<ErrorResponse> handleJobExecutionException(
            JobExecutionException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.error("[{}] Job execution exception: {}", traceId, ex.getMessage(), ex);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.JOB_START_FAILED)
                .message("Failed to execute batch job: " + ex.getMessage())
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    /**
     * Handle Feign exceptions (from data-persister communication).
     */
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorResponse> handleFeignException(
            FeignException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.error("[{}] Feign exception communicating with data-persister: status={}", 
                traceId, ex.status(), ex);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.SERVICE_UNAVAILABLE)
                .message("Failed to communicate with persistence service")
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(response);
    }

    /**
     * Handle file not found exceptions.
     */
    @ExceptionHandler(NoSuchFileException.class)
    public ResponseEntity<ErrorResponse> handleNoSuchFile(
            NoSuchFileException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.warn("[{}] File not found: {}", traceId, ex.getFile());
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.UPLOAD_NOT_FOUND)
                .message("Upload file not found: " + ex.getFile())
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    /**
     * Handle I/O exceptions during file processing.
     */
    @ExceptionHandler(IOException.class)
    public ResponseEntity<ErrorResponse> handleIOException(
            IOException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.error("[{}] I/O error during processing: {}", traceId, ex.getMessage(), ex);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.CHUNK_FORWARD_FAILED)
                .message("Failed to process file data: " + ex.getMessage())
                .path(request.getRequestURI())
                .traceId(traceId)
                .build();
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    /**
     * Handle database access exceptions (H2, JDBC).
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorResponse> handleDataAccess(
            DataAccessException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        String rootCause = getRootCauseMessage(ex);
        log.error("[{}] Database access error: {}", traceId, rootCause, ex);
        
        ErrorResponse response = ErrorResponse.builder()
                .errorCode(ErrorCodes.JOB_START_FAILED)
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
