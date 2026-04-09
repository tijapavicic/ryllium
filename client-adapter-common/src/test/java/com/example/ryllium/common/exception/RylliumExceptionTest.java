package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for RylliumException - the base exception class.
 */
class RylliumExceptionTest {

    @Nested
    @DisplayName("Constructor Tests")
    class ConstructorTests {

        @Test
        @DisplayName("Should create exception with error code only")
        void createWithErrorCodeOnly() {
            RylliumException ex = new RylliumException(ErrorCodes.INTERNAL_ERROR);

            assertEquals(ErrorCodes.INTERNAL_ERROR, ex.getErrorCode());
            assertEquals("INTERNAL_ERROR", ex.getErrorCodeName());
            assertEquals(ErrorCodes.INTERNAL_ERROR.getDefaultMessage(), ex.getMessage());
            assertTrue(ex.getDetails().isEmpty());
            assertEquals(500, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should create exception with error code and custom message")
        void createWithErrorCodeAndMessage() {
            RylliumException ex = new RylliumException(
                    ErrorCodes.VALIDATION_FAILED,
                    "Custom validation message"
            );

            assertEquals(ErrorCodes.VALIDATION_FAILED, ex.getErrorCode());
            assertEquals("Custom validation message", ex.getMessage());
            assertEquals(400, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should create exception with error code, message and cause")
        void createWithErrorCodeMessageAndCause() {
            Throwable cause = new IllegalArgumentException("Original error");
            RylliumException ex = new RylliumException(
                    ErrorCodes.INTERNAL_ERROR,
                    "Wrapper message",
                    cause
            );

            assertEquals(ErrorCodes.INTERNAL_ERROR, ex.getErrorCode());
            assertEquals("Wrapper message", ex.getMessage());
            assertSame(cause, ex.getCause());
        }

        @Test
        @DisplayName("Should create exception with details list")
        void createWithDetailsList() {
            List<String> details = List.of("Error 1", "Error 2", "Error 3");
            RylliumException ex = new RylliumException(
                    ErrorCodes.VALIDATION_FAILED,
                    "Multiple validation errors",
                    details
            );

            assertEquals(3, ex.getDetails().size());
            assertEquals("Error 1", ex.getDetails().get(0));
            assertEquals("Error 2", ex.getDetails().get(1));
            assertEquals("Error 3", ex.getDetails().get(2));
        }

        @Test
        @DisplayName("Should create exception with varargs details")
        void createWithVarargsDetails() {
            RylliumException ex = new RylliumException(
                    ErrorCodes.VALIDATION_FAILED,
                    "Multiple validation errors",
                    "Field A invalid", "Field B required"
            );

            assertEquals(2, ex.getDetails().size());
            assertTrue(ex.getDetails().contains("Field A invalid"));
            assertTrue(ex.getDetails().contains("Field B required"));
        }

        @Test
        @DisplayName("Should create exception wrapping another exception")
        void createWrappingAnotherException() {
            Throwable cause = new RuntimeException("Root cause message");
            RylliumException ex = new RylliumException(ErrorCodes.INTERNAL_ERROR, cause);

            assertEquals(ErrorCodes.INTERNAL_ERROR, ex.getErrorCode());
            assertEquals("Root cause message", ex.getMessage());
            assertSame(cause, ex.getCause());
        }

        @Test
        @DisplayName("Should handle null details list gracefully")
        void handleNullDetailsList() {
            RylliumException ex = new RylliumException(
                    ErrorCodes.INTERNAL_ERROR,
                    "Message",
                    (List<String>) null
            );

            assertNotNull(ex.getDetails());
            assertTrue(ex.getDetails().isEmpty());
        }

        @Test
        @DisplayName("Should handle null varargs details gracefully")
        void handleNullVarargsDetails() {
            RylliumException ex = new RylliumException(
                    ErrorCodes.INTERNAL_ERROR,
                    "Message",
                    (String[]) null
            );

            assertNotNull(ex.getDetails());
            assertTrue(ex.getDetails().isEmpty());
        }
    }

    @Nested
    @DisplayName("HTTP Status Mapping Tests")
    class HttpStatusMappingTests {

        @Test
        @DisplayName("Should map BAD_REQUEST errors to 400")
        void mapBadRequestTo400() {
            RylliumException ex = new RylliumException(ErrorCodes.VALIDATION_FAILED);
            assertEquals(400, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should map NOT_FOUND errors to 404")
        void mapNotFoundTo404() {
            RylliumException ex = new RylliumException(ErrorCodes.UPLOAD_NOT_FOUND);
            assertEquals(404, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should map CONFLICT errors to 409")
        void mapConflictTo409() {
            RylliumException ex = new RylliumException(ErrorCodes.UPLOAD_ALREADY_FINALIZED);
            assertEquals(409, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should map INTERNAL_SERVER_ERROR to 500")
        void mapInternalErrorTo500() {
            RylliumException ex = new RylliumException(ErrorCodes.INTERNAL_ERROR);
            assertEquals(500, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should map SERVICE_UNAVAILABLE to 503")
        void mapServiceUnavailableTo503() {
            RylliumException ex = new RylliumException(ErrorCodes.SERVICE_UNAVAILABLE);
            assertEquals(503, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should map GATEWAY_TIMEOUT to 504")
        void mapGatewayTimeoutTo504() {
            RylliumException ex = new RylliumException(ErrorCodes.SERVICE_TIMEOUT);
            assertEquals(504, ex.getHttpStatus());
        }
    }

    @Nested
    @DisplayName("Error Code Category Tests")
    class ErrorCodeCategoryTests {

        @Test
        @DisplayName("Upload errors should have UPLOAD category")
        void uploadErrorsHaveUploadCategory() {
            RylliumException ex = new RylliumException(ErrorCodes.UPLOAD_NOT_FOUND);
            assertEquals(ErrorCodes.Category.UPLOAD, ex.getErrorCode().getCategory());
        }

        @Test
        @DisplayName("Batch errors should have BATCH category")
        void batchErrorsHaveBatchCategory() {
            RylliumException ex = new RylliumException(ErrorCodes.JOB_START_FAILED);
            assertEquals(ErrorCodes.Category.BATCH, ex.getErrorCode().getCategory());
        }

        @Test
        @DisplayName("Persistence errors should have PERSISTENCE category")
        void persistenceErrorsHavePersistenceCategory() {
            RylliumException ex = new RylliumException(ErrorCodes.PERSISTENCE_FAILED);
            assertEquals(ErrorCodes.Category.PERSISTENCE, ex.getErrorCode().getCategory());
        }

        @Test
        @DisplayName("Service errors should have SERVICE category")
        void serviceErrorsHaveServiceCategory() {
            RylliumException ex = new RylliumException(ErrorCodes.SERVICE_UNAVAILABLE);
            assertEquals(ErrorCodes.Category.SERVICE, ex.getErrorCode().getCategory());
        }

        @Test
        @DisplayName("Validation errors should have VALIDATION category")
        void validationErrorsHaveValidationCategory() {
            RylliumException ex = new RylliumException(ErrorCodes.VALIDATION_FAILED);
            assertEquals(ErrorCodes.Category.VALIDATION, ex.getErrorCode().getCategory());
        }

        @Test
        @DisplayName("Internal errors should have INTERNAL category")
        void internalErrorsHaveInternalCategory() {
            RylliumException ex = new RylliumException(ErrorCodes.INTERNAL_ERROR);
            assertEquals(ErrorCodes.Category.INTERNAL, ex.getErrorCode().getCategory());
        }
    }

    @Nested
    @DisplayName("Root Cause Tests")
    class RootCauseTests {

        @Test
        @DisplayName("Should return message when no cause")
        void getRootCauseMessageWhenNoCause() {
            RylliumException ex = new RylliumException(ErrorCodes.INTERNAL_ERROR, "Direct error");

            assertEquals("Direct error", ex.getRootCauseMessage());
        }

        @Test
        @DisplayName("Should return root cause message from exception chain")
        void getRootCauseMessageFromChain() {
            Throwable root = new IllegalStateException("Root problem");
            Throwable middle = new RuntimeException("Middle layer", root);
            RylliumException ex = new RylliumException(ErrorCodes.INTERNAL_ERROR, "Top level", middle);

            assertEquals("Root problem", ex.getRootCauseMessage());
        }
    }

    @Nested
    @DisplayName("Immutability Tests")
    class ImmutabilityTests {

        @Test
        @DisplayName("Details list should be immutable")
        void detailsListShouldBeImmutable() {
            RylliumException ex = new RylliumException(
                    ErrorCodes.VALIDATION_FAILED,
                    "Message",
                    List.of("Error 1")
            );

            assertThrows(UnsupportedOperationException.class, () ->
                    ex.getDetails().add("New error")
            );
        }
    }
}

