package com.example.ryllium.gateway.config;

import com.example.ryllium.common.dto.ErrorResponse;
import com.example.ryllium.common.exception.BaseExceptionHandler;
import com.example.ryllium.common.exception.RylliumException;
import com.example.ryllium.common.exception.ServiceCommunicationException;
import feign.FeignException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.ConnectException;

/**
 * Global exception handler for the API Gateway service.
 * 
 * <p>Extends {@link BaseExceptionHandler} for common exception handling
 * and adds gateway-specific handlers for Feign exceptions.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends BaseExceptionHandler {

    private static final String SERVICE_NAME = "API Gateway";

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

    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorResponse> handleFeignException(
            FeignException ex, HttpServletRequest request) {
        
        String traceId = generateTraceId();
        log.error("[{}] Feign exception: status={} message={}", 
                traceId, ex.status(), ex.getMessage());
        
        // Extract downstream service name from URL
        String serviceName = extractServiceName(ex.request().url());
        
        // Try to parse the error response from downstream
        ServiceCommunicationException sce = new ServiceCommunicationException(
                serviceName,
                ex.status(),
                null,
                String.format("Service communication error: %s", ex.contentUTF8())
        );
        
        return super.handleServiceCommunicationException(sce, request);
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

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return super.handleMediaTypeNotSupported(ex, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(
            Exception ex, HttpServletRequest request) {
        return super.handleGenericException(ex, request, SERVICE_NAME);
    }

    /**
     * Extract service name from Feign URL for logging.
     */
    private String extractServiceName(String url) {
        try {
            if (url.contains("batch-processor")) return "BatchProcessor";
            if (url.contains("data-persister")) return "DataPersister";
            return "Unknown";
        } catch (Exception e) {
            return "Unknown";
        }
    }
}
