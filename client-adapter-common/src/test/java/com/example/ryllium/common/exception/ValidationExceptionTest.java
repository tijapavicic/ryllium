package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for ValidationException.
 */
class ValidationExceptionTest {

    @Nested
    @DisplayName("Constructor Tests")
    class ConstructorTests {

        @Test
        @DisplayName("Should create exception with message only")
        void createWithMessageOnly() {
            ValidationException ex = new ValidationException("Validation failed");

            assertEquals(ErrorCodes.VALIDATION_FAILED, ex.getErrorCode());
            assertEquals("Validation failed", ex.getMessage());
            assertTrue(ex.getDetails().isEmpty());
            assertEquals(400, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should create exception with message and validation errors")
        void createWithMessageAndErrors() {
            List<String> errors = List.of(
                    "Field 'name' must not be blank",
                    "Field 'email' must be valid email"
            );
            ValidationException ex = new ValidationException("Multiple validation errors", errors);

            assertEquals(ErrorCodes.VALIDATION_FAILED, ex.getErrorCode());
            assertEquals("Multiple validation errors", ex.getMessage());
            assertEquals(2, ex.getDetails().size());
            assertTrue(ex.getDetails().contains("Field 'name' must not be blank"));
            assertTrue(ex.getDetails().contains("Field 'email' must be valid email"));
        }

        @Test
        @DisplayName("Should create exception with errorCode and message")
        void createWithErrorCodeAndMessage() {
            ValidationException ex = new ValidationException(
                    ErrorCodes.MISSING_PARAMETER,
                    "Required parameter missing"
            );

            assertEquals(ErrorCodes.MISSING_PARAMETER, ex.getErrorCode());
            assertEquals("Required parameter missing", ex.getMessage());
        }

        @Test
        @DisplayName("Should create exception with errorCode, message and validation errors")
        void createWithErrorCodeMessageAndErrors() {
            List<String> errors = List.of("param1 is required", "param2 is invalid");
            ValidationException ex = new ValidationException(
                    ErrorCodes.INVALID_PARAMETER,
                    "Invalid request parameters",
                    errors
            );

            assertEquals(ErrorCodes.INVALID_PARAMETER, ex.getErrorCode());
            assertEquals("Invalid request parameters", ex.getMessage());
            assertEquals(2, ex.getDetails().size());
        }
    }

    @Nested
    @DisplayName("Factory Method Tests")
    class FactoryMethodTests {

        @Test
        @DisplayName("missingParameter should create MISSING_PARAMETER exception")
        void missingParameterFactory() {
            ValidationException ex = ValidationException.missingParameter("uploadId");

            assertEquals(ErrorCodes.MISSING_PARAMETER, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("uploadId"));
            assertTrue(ex.getMessage().contains("missing"));
            assertEquals(400, ex.getHttpStatus());
        }

        @Test
        @DisplayName("invalidParameter should create INVALID_PARAMETER exception")
        void invalidParameterFactory() {
            ValidationException ex = ValidationException.invalidParameter("chunkIndex", -5);

            assertEquals(ErrorCodes.INVALID_PARAMETER, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("chunkIndex"));
            assertTrue(ex.getMessage().contains("-5"));
            assertEquals(400, ex.getHttpStatus());
        }

        @Test
        @DisplayName("invalidParameter should handle null value")
        void invalidParameterWithNullValue() {
            ValidationException ex = ValidationException.invalidParameter("filename", null);

            assertEquals(ErrorCodes.INVALID_PARAMETER, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("filename"));
            assertTrue(ex.getMessage().contains("null"));
        }

        @Test
        @DisplayName("invalidParameter should handle empty string value")
        void invalidParameterWithEmptyStringValue() {
            ValidationException ex = ValidationException.invalidParameter("filename", "");

            assertEquals(ErrorCodes.INVALID_PARAMETER, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("filename"));
        }
    }

    @Nested
    @DisplayName("HTTP Status Tests")
    class HttpStatusTests {

        @Test
        @DisplayName("VALIDATION_FAILED should map to 400")
        void validationFailedMapsTo400() {
            ValidationException ex = new ValidationException("Error");
            assertEquals(400, ex.getHttpStatus());
        }

        @Test
        @DisplayName("MISSING_PARAMETER should map to 400")
        void missingParameterMapsTo400() {
            ValidationException ex = ValidationException.missingParameter("param");
            assertEquals(400, ex.getHttpStatus());
        }

        @Test
        @DisplayName("INVALID_PARAMETER should map to 400")
        void invalidParameterMapsTo400() {
            ValidationException ex = ValidationException.invalidParameter("param", "value");
            assertEquals(400, ex.getHttpStatus());
        }
    }

    @Nested
    @DisplayName("Category Tests")
    class CategoryTests {

        @Test
        @DisplayName("All validation exceptions should have VALIDATION category")
        void validationExceptionsHaveValidationCategory() {
            assertEquals(ErrorCodes.Category.VALIDATION,
                    new ValidationException("error").getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.VALIDATION,
                    ValidationException.missingParameter("p").getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.VALIDATION,
                    ValidationException.invalidParameter("p", "v").getErrorCode().getCategory());
        }
    }

    @Nested
    @DisplayName("Details Tests")
    class DetailsTests {

        @Test
        @DisplayName("Should preserve order of validation errors")
        void preserveOrderOfErrors() {
            List<String> errors = List.of("Error 1", "Error 2", "Error 3");
            ValidationException ex = new ValidationException("Errors", errors);

            assertEquals("Error 1", ex.getDetails().get(0));
            assertEquals("Error 2", ex.getDetails().get(1));
            assertEquals("Error 3", ex.getDetails().get(2));
        }

        @Test
        @DisplayName("Should handle empty validation errors list")
        void handleEmptyErrorsList() {
            ValidationException ex = new ValidationException("Error", List.of());

            assertTrue(ex.getDetails().isEmpty());
        }

        @Test
        @DisplayName("Should handle many validation errors")
        void handleManyErrors() {
            List<String> errors = List.of(
                    "field1 is required",
                    "field2 is required",
                    "field3 is required",
                    "field4 is required",
                    "field5 is required"
            );
            ValidationException ex = new ValidationException("Multiple errors", errors);

            assertEquals(5, ex.getDetails().size());
        }
    }

    @Nested
    @DisplayName("Edge Case Tests")
    class EdgeCaseTests {

        @Test
        @DisplayName("Should handle special characters in parameter name")
        void handleSpecialCharactersInParameterName() {
            ValidationException ex = ValidationException.missingParameter("request.body['items'][0].id");

            assertTrue(ex.getMessage().contains("request.body['items'][0].id"));
        }

        @Test
        @DisplayName("Should handle unicode in parameter value")
        void handleUnicodeInParameterValue() {
            ValidationException ex = ValidationException.invalidParameter("name", "テスト");

            assertTrue(ex.getMessage().contains("テスト"));
        }
    }
}

