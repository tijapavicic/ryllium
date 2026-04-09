package com.example.ryllium.common.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for ErrorCodes enum.
 * Validates HTTP status mapping, categories, and enum integrity.
 */
class ErrorCodesTest {

    @Nested
    @DisplayName("HTTP Status Mapping Tests")
    class HttpStatusMappingTests {

        @ParameterizedTest
        @EnumSource(ErrorCodes.class)
        @DisplayName("All error codes should have a valid HTTP status")
        void allErrorCodesHaveValidHttpStatus(ErrorCodes errorCode) {
            assertNotNull(errorCode.getHttpStatus());
            assertTrue(errorCode.getStatusCode() >= 400 && errorCode.getStatusCode() < 600,
                    "Error codes should map to 4xx or 5xx status: " + errorCode);
        }

        @Test
        @DisplayName("NOT_FOUND errors should map to 404")
        void notFoundErrorsMapTo404() {
            assertEquals(HttpStatus.NOT_FOUND, ErrorCodes.UPLOAD_NOT_FOUND.getHttpStatus());
            assertEquals(HttpStatus.NOT_FOUND, ErrorCodes.JOB_NOT_FOUND.getHttpStatus());
            assertEquals(404, ErrorCodes.UPLOAD_NOT_FOUND.getStatusCode());
            assertEquals(404, ErrorCodes.JOB_NOT_FOUND.getStatusCode());
        }

        @Test
        @DisplayName("BAD_REQUEST errors should map to 400")
        void badRequestErrorsMapTo400() {
            assertEquals(HttpStatus.BAD_REQUEST, ErrorCodes.FILE_TOO_LARGE.getHttpStatus());
            assertEquals(HttpStatus.BAD_REQUEST, ErrorCodes.INVALID_CHUNK_INDEX.getHttpStatus());
            assertEquals(HttpStatus.BAD_REQUEST, ErrorCodes.CSV_PARSE_ERROR.getHttpStatus());
            assertEquals(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED.getHttpStatus());
            assertEquals(HttpStatus.BAD_REQUEST, ErrorCodes.MISSING_PARAMETER.getHttpStatus());
            assertEquals(HttpStatus.BAD_REQUEST, ErrorCodes.INVALID_PARAMETER.getHttpStatus());
        }

        @Test
        @DisplayName("CONFLICT errors should map to 409")
        void conflictErrorsMapTo409() {
            assertEquals(HttpStatus.CONFLICT, ErrorCodes.UPLOAD_ALREADY_FINALIZED.getHttpStatus());
            assertEquals(HttpStatus.CONFLICT, ErrorCodes.JOB_ALREADY_RUNNING.getHttpStatus());
            assertEquals(HttpStatus.CONFLICT, ErrorCodes.DUPLICATE_RECORD.getHttpStatus());
            assertEquals(409, ErrorCodes.UPLOAD_ALREADY_FINALIZED.getStatusCode());
        }

        @Test
        @DisplayName("INTERNAL_SERVER_ERROR should map to 500")
        void internalServerErrorMapsto500() {
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.CHUNK_FORWARD_FAILED.getHttpStatus());
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.JOB_START_FAILED.getHttpStatus());
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.PERSISTENCE_FAILED.getHttpStatus());
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.INTERNAL_ERROR.getHttpStatus());
            assertEquals(500, ErrorCodes.INTERNAL_ERROR.getStatusCode());
        }

        @Test
        @DisplayName("SERVICE_UNAVAILABLE should map to 503")
        void serviceUnavailableMapsTo503() {
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.SERVICE_UNAVAILABLE.getHttpStatus());
            assertEquals(503, ErrorCodes.SERVICE_UNAVAILABLE.getStatusCode());
        }

        @Test
        @DisplayName("GATEWAY_TIMEOUT should map to 504")
        void gatewayTimeoutMapsTo504() {
            assertEquals(HttpStatus.GATEWAY_TIMEOUT, ErrorCodes.SERVICE_TIMEOUT.getHttpStatus());
            assertEquals(504, ErrorCodes.SERVICE_TIMEOUT.getStatusCode());
        }

        @Test
        @DisplayName("BAD_GATEWAY should map to 502")
        void badGatewayMapsTo502() {
            assertEquals(HttpStatus.BAD_GATEWAY, ErrorCodes.DOWNSTREAM_ERROR.getHttpStatus());
            assertEquals(502, ErrorCodes.DOWNSTREAM_ERROR.getStatusCode());
        }
    }

    @Nested
    @DisplayName("Category Tests")
    class CategoryTests {

        @ParameterizedTest
        @EnumSource(ErrorCodes.class)
        @DisplayName("All error codes should have a category")
        void allErrorCodesHaveCategory(ErrorCodes errorCode) {
            assertNotNull(errorCode.getCategory());
        }

        @Test
        @DisplayName("UPLOAD category should contain upload-related errors")
        void uploadCategoryContainsUploadErrors() {
            Set<ErrorCodes> uploadErrors = EnumSet.of(
                    ErrorCodes.UPLOAD_NOT_FOUND,
                    ErrorCodes.FILE_TOO_LARGE,
                    ErrorCodes.INVALID_CHUNK_INDEX,
                    ErrorCodes.UPLOAD_ALREADY_FINALIZED,
                    ErrorCodes.CHUNK_FORWARD_FAILED
            );

            for (ErrorCodes error : uploadErrors) {
                assertEquals(ErrorCodes.Category.UPLOAD, error.getCategory(),
                        error + " should have UPLOAD category");
            }
        }

        @Test
        @DisplayName("BATCH category should contain batch-related errors")
        void batchCategoryContainsBatchErrors() {
            Set<ErrorCodes> batchErrors = EnumSet.of(
                    ErrorCodes.JOB_START_FAILED,
                    ErrorCodes.JOB_NOT_FOUND,
                    ErrorCodes.JOB_ALREADY_RUNNING,
                    ErrorCodes.CSV_PARSE_ERROR,
                    ErrorCodes.UNSUPPORTED_FILE_FORMAT
            );

            for (ErrorCodes error : batchErrors) {
                assertEquals(ErrorCodes.Category.BATCH, error.getCategory(),
                        error + " should have BATCH category");
            }
        }

        @Test
        @DisplayName("PERSISTENCE category should contain persistence-related errors")
        void persistenceCategoryContainsPersistenceErrors() {
            Set<ErrorCodes> persistenceErrors = EnumSet.of(
                    ErrorCodes.PERSISTENCE_FAILED,
                    ErrorCodes.DUPLICATE_RECORD,
                    ErrorCodes.DATA_VALIDATION_FAILED
            );

            for (ErrorCodes error : persistenceErrors) {
                assertEquals(ErrorCodes.Category.PERSISTENCE, error.getCategory(),
                        error + " should have PERSISTENCE category");
            }
        }

        @Test
        @DisplayName("SERVICE category should contain service-related errors")
        void serviceCategoryContainsServiceErrors() {
            Set<ErrorCodes> serviceErrors = EnumSet.of(
                    ErrorCodes.SERVICE_UNAVAILABLE,
                    ErrorCodes.SERVICE_TIMEOUT,
                    ErrorCodes.DOWNSTREAM_ERROR
            );

            for (ErrorCodes error : serviceErrors) {
                assertEquals(ErrorCodes.Category.SERVICE, error.getCategory(),
                        error + " should have SERVICE category");
            }
        }

        @Test
        @DisplayName("VALIDATION category should contain validation-related errors")
        void validationCategoryContainsValidationErrors() {
            Set<ErrorCodes> validationErrors = EnumSet.of(
                    ErrorCodes.VALIDATION_FAILED,
                    ErrorCodes.MISSING_PARAMETER,
                    ErrorCodes.INVALID_PARAMETER
            );

            for (ErrorCodes error : validationErrors) {
                assertEquals(ErrorCodes.Category.VALIDATION, error.getCategory(),
                        error + " should have VALIDATION category");
            }
        }

        @Test
        @DisplayName("INTERNAL category should contain internal errors")
        void internalCategoryContainsInternalErrors() {
            assertEquals(ErrorCodes.Category.INTERNAL, ErrorCodes.INTERNAL_ERROR.getCategory());
        }
    }

    @Nested
    @DisplayName("Default Message Tests")
    class DefaultMessageTests {

        @ParameterizedTest
        @EnumSource(ErrorCodes.class)
        @DisplayName("All error codes should have a non-empty default message")
        void allErrorCodesHaveDefaultMessage(ErrorCodes errorCode) {
            assertNotNull(errorCode.getDefaultMessage());
            assertFalse(errorCode.getDefaultMessage().isBlank(),
                    errorCode + " should have a non-blank default message");
        }

        @Test
        @DisplayName("Default messages should be descriptive")
        void defaultMessagesAreDescriptive() {
            assertTrue(ErrorCodes.UPLOAD_NOT_FOUND.getDefaultMessage().toLowerCase().contains("upload"));
            assertTrue(ErrorCodes.FILE_TOO_LARGE.getDefaultMessage().toLowerCase().contains("size"));
            assertTrue(ErrorCodes.JOB_NOT_FOUND.getDefaultMessage().toLowerCase().contains("job"));
            assertTrue(ErrorCodes.SERVICE_UNAVAILABLE.getDefaultMessage().toLowerCase().contains("service"));
        }
    }

    @Nested
    @DisplayName("Enum Integrity Tests")
    class EnumIntegrityTests {

        @Test
        @DisplayName("All Category values should be used")
        void allCategoriesAreUsed() {
            Set<ErrorCodes.Category> usedCategories = EnumSet.noneOf(ErrorCodes.Category.class);
            for (ErrorCodes code : ErrorCodes.values()) {
                usedCategories.add(code.getCategory());
            }

            assertEquals(EnumSet.allOf(ErrorCodes.Category.class), usedCategories,
                    "All categories should be used by at least one error code");
        }

        @Test
        @DisplayName("Error code names should be in UPPER_SNAKE_CASE")
        void errorCodeNamesInUpperSnakeCase() {
            for (ErrorCodes code : ErrorCodes.values()) {
                String name = code.name();
                assertTrue(name.equals(name.toUpperCase()),
                        "Error code name should be uppercase: " + name);
                assertFalse(name.contains(" "),
                        "Error code name should not contain spaces: " + name);
            }
        }

        @Test
        @DisplayName("Should have expected number of error codes")
        void expectedNumberOfErrorCodes() {
            // This test documents the current number of error codes
            // and will fail if new codes are added without updating tests
            int expectedCount = 20; // Update this when adding new codes
            assertEquals(expectedCount, ErrorCodes.values().length,
                    "Number of error codes changed - update this test and add new tests");
        }
    }

    @Nested
    @DisplayName("valueOf Tests")
    class ValueOfTests {

        @Test
        @DisplayName("Should retrieve error code by name")
        void retrieveByName() {
            assertEquals(ErrorCodes.INTERNAL_ERROR, ErrorCodes.valueOf("INTERNAL_ERROR"));
            assertEquals(ErrorCodes.UPLOAD_NOT_FOUND, ErrorCodes.valueOf("UPLOAD_NOT_FOUND"));
        }

        @Test
        @DisplayName("Should throw exception for invalid name")
        void throwForInvalidName() {
            assertThrows(IllegalArgumentException.class, () ->
                    ErrorCodes.valueOf("INVALID_CODE_NAME"));
        }
    }
}

