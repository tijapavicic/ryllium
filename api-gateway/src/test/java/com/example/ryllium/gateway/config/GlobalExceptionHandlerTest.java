package com.example.ryllium.gateway.config;

import com.example.ryllium.common.dto.ErrorCodes;
import com.example.ryllium.common.dto.ErrorResponse;
import com.example.ryllium.common.exception.ResourceNotFoundException;
import com.example.ryllium.common.exception.ServiceCommunicationException;
import com.example.ryllium.common.exception.ValidationException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import java.net.ConnectException;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for GlobalExceptionHandler.
 * Verifies proper error response generation for all exception types.
 */
class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private HttpServletRequest mockRequest;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        mockRequest = mock(HttpServletRequest.class);
        when(mockRequest.getRequestURI()).thenReturn("/api/test");
    }

    @Nested
    @DisplayName("Ryllium Business Exceptions")
    class RylliumExceptionTests {

        @Test
        @DisplayName("Should return 404 for ResourceNotFoundException")
        void handleResourceNotFoundException() {
            ResourceNotFoundException ex = new ResourceNotFoundException(
                    ErrorCodes.JOB_NOT_FOUND,
                    "Job with ID 'xyz' not found"
            );

            ResponseEntity<ErrorResponse> response = handler.handleRylliumException(ex, mockRequest);

            assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(ErrorCodes.JOB_NOT_FOUND.name(), response.getBody().errorCode());
            assertEquals("Job with ID 'xyz' not found", response.getBody().message());
            assertEquals("/api/test", response.getBody().path());
        }

        @Test
        @DisplayName("Should return 400 for ValidationException")
        void handleValidationException() {
            ValidationException ex = new ValidationException(
                    "Invalid input",
                    List.of("filename must not be blank", "totalBytes must be positive")
            );

            ResponseEntity<ErrorResponse> response = handler.handleRylliumException(ex, mockRequest);

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(ErrorCodes.VALIDATION_FAILED.name(), response.getBody().errorCode());
        }
    }

    @Nested
    @DisplayName("Service Communication Exceptions")
    class ServiceCommunicationExceptionTests {

        @Test
        @DisplayName("Should return 502 for downstream 5xx errors")
        void handleDownstream5xxError() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "BatchProcessor", 500, ErrorCodes.SERVICE_UNAVAILABLE.name(), "Internal server error"
            );

            ResponseEntity<ErrorResponse> response = handler.handleServiceCommunicationException(ex, mockRequest);

            assertEquals(HttpStatus.BAD_GATEWAY, response.getStatusCode());
            assertEquals(ErrorCodes.SERVICE_UNAVAILABLE.name(), response.getBody().errorCode());
        }

        @Test
        @DisplayName("Should return 400 for downstream 4xx errors")
        void handleDownstream4xxError() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "BatchProcessor", 400, ErrorCodes.VALIDATION_FAILED.name(), "Bad request"
            );

            ResponseEntity<ErrorResponse> response = handler.handleServiceCommunicationException(ex, mockRequest);

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        }
    }

    @Nested
    @DisplayName("Connection Exceptions")
    class ConnectionExceptionTests {

        @Test
        @DisplayName("Should return 503 for ConnectException")
        void handleConnectException() {
            ConnectException ex = new ConnectException("Connection refused");

            ResponseEntity<ErrorResponse> response = handler.handleConnectException(ex, mockRequest);

            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
            assertEquals(ErrorCodes.SERVICE_UNAVAILABLE.name(), response.getBody().errorCode());
            assertTrue(response.getBody().message().contains("Unable to connect"));
        }
    }

    @Nested
    @DisplayName("Validation Exceptions")
    class ValidationExceptionTests {

        @Test
        @DisplayName("Should return 400 with field errors for MethodArgumentNotValidException")
        void handleMethodArgumentNotValid() {
            BindingResult bindingResult = mock(BindingResult.class);
            FieldError fieldError = new FieldError("request", "filename", "must not be blank");
            when(bindingResult.getAllErrors()).thenReturn(List.of(fieldError));

            MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
            when(ex.getBindingResult()).thenReturn(bindingResult);

            ResponseEntity<ErrorResponse> response = handler.handleValidationException(ex, mockRequest);

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
            assertEquals(ErrorCodes.VALIDATION_FAILED.name(), response.getBody().errorCode());
            assertNotNull(response.getBody().details());
            assertTrue(response.getBody().details().stream()
                    .anyMatch(d -> d.contains("filename")));
        }

        @Test
        @DisplayName("Should return 400 with details for ConstraintViolationException")
        void handleConstraintViolation() {
            @SuppressWarnings("unchecked")
            ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
            when(violation.getPropertyPath()).thenReturn(mock(jakarta.validation.Path.class));
            when(violation.getMessage()).thenReturn("must be positive");

            ConstraintViolationException ex = new ConstraintViolationException(Set.of(violation));

            ResponseEntity<ErrorResponse> response = handler.handleConstraintViolation(ex, mockRequest);

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
            assertEquals(ErrorCodes.VALIDATION_FAILED.name(), response.getBody().errorCode());
        }

        @Test
        @DisplayName("Should return 400 for missing parameter")
        void handleMissingParameter() {
            MissingServletRequestParameterException ex = new MissingServletRequestParameterException(
                    "filename", "String"
            );

            ResponseEntity<ErrorResponse> response = handler.handleMissingParameter(ex, mockRequest);

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
            assertEquals(ErrorCodes.MISSING_PARAMETER.name(), response.getBody().errorCode());
            assertTrue(response.getBody().message().contains("filename"));
        }
    }

    @Nested
    @DisplayName("Generic Exception Handling")
    class GenericExceptionTests {

        @Test
        @DisplayName("Should return 500 for unexpected exceptions")
        void handleGenericException() {
            RuntimeException ex = new RuntimeException("Something went wrong");

            ResponseEntity<ErrorResponse> response = handler.handleGenericException(ex, mockRequest);

            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
            assertEquals(ErrorCodes.INTERNAL_ERROR.name(), response.getBody().errorCode());
        }
    }

    @Nested
    @DisplayName("Error Response Structure")
    class ErrorResponseStructureTests {

        @Test
        @DisplayName("Error response should include timestamp")
        void errorResponseShouldHaveTimestamp() {
            ResourceNotFoundException ex = ResourceNotFoundException.jobNotFound("xyz");

            ResponseEntity<ErrorResponse> response = handler.handleRylliumException(ex, mockRequest);

            assertNotNull(response.getBody().timestamp());
        }

        @Test
        @DisplayName("Error response should include request path")
        void errorResponseShouldHavePath() {
            when(mockRequest.getRequestURI()).thenReturn("/api/upload/123/chunk");
            ResourceNotFoundException ex = ResourceNotFoundException.jobNotFound("xyz");

            ResponseEntity<ErrorResponse> response = handler.handleRylliumException(ex, mockRequest);

            assertEquals("/api/upload/123/chunk", response.getBody().path());
        }

        @Test
        @DisplayName("Error response should include trace ID")
        void errorResponseShouldHaveTraceId() {
            ResourceNotFoundException ex = ResourceNotFoundException.jobNotFound("xyz");

            ResponseEntity<ErrorResponse> response = handler.handleRylliumException(ex, mockRequest);

            assertNotNull(response.getBody().traceId());
            assertEquals(8, response.getBody().traceId().length());
        }
    }
}

