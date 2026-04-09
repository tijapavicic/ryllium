package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for PersistenceException.
 */
class PersistenceExceptionTest {

    @Nested
    @DisplayName("Constructor Tests")
    class ConstructorTests {

        @Test
        @DisplayName("Should create exception with message only")
        void createWithMessageOnly() {
            PersistenceException ex = new PersistenceException("Database write failed");

            assertEquals(ErrorCodes.PERSISTENCE_FAILED, ex.getErrorCode());
            assertEquals("Database write failed", ex.getMessage());
            assertEquals(500, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should create exception with message and cause")
        void createWithMessageAndCause() {
            Throwable cause = new RuntimeException("Connection timeout");
            PersistenceException ex = new PersistenceException("Database unavailable", cause);

            assertEquals(ErrorCodes.PERSISTENCE_FAILED, ex.getErrorCode());
            assertEquals("Database unavailable", ex.getMessage());
            assertSame(cause, ex.getCause());
        }

        @Test
        @DisplayName("Should create exception with errorCode and message")
        void createWithErrorCodeAndMessage() {
            PersistenceException ex = new PersistenceException(
                    ErrorCodes.DUPLICATE_RECORD,
                    "Record already exists"
            );

            assertEquals(ErrorCodes.DUPLICATE_RECORD, ex.getErrorCode());
            assertEquals("Record already exists", ex.getMessage());
            assertEquals(409, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should create exception with errorCode, message and cause")
        void createWithErrorCodeMessageAndCause() {
            Throwable cause = new RuntimeException("Unique constraint violation");
            PersistenceException ex = new PersistenceException(
                    ErrorCodes.DUPLICATE_RECORD,
                    "Duplicate key error",
                    cause
            );

            assertEquals(ErrorCodes.DUPLICATE_RECORD, ex.getErrorCode());
            assertEquals("Duplicate key error", ex.getMessage());
            assertSame(cause, ex.getCause());
        }
    }

    @Nested
    @DisplayName("Factory Method Tests")
    class FactoryMethodTests {

        @Test
        @DisplayName("duplicateKey should create DUPLICATE_RECORD exception")
        void duplicateKeyFactory() {
            PersistenceException ex = PersistenceException.duplicateKey("user-123");

            assertEquals(ErrorCodes.DUPLICATE_RECORD, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("user-123"));
            assertTrue(ex.getMessage().contains("already exists"));
            assertEquals(409, ex.getHttpStatus());
        }

        @Test
        @DisplayName("connectionFailed should create PERSISTENCE_FAILED exception with cause")
        void connectionFailedFactory() {
            Throwable cause = new RuntimeException("Connection refused");
            PersistenceException ex = PersistenceException.connectionFailed("MongoDB", cause);

            assertEquals(ErrorCodes.PERSISTENCE_FAILED, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("MongoDB"));
            assertTrue(ex.getMessage().contains("connect"));
            assertSame(cause, ex.getCause());
            assertEquals(500, ex.getHttpStatus());
        }
    }

    @Nested
    @DisplayName("Error Code Tests")
    class ErrorCodeTests {

        @Test
        @DisplayName("PERSISTENCE_FAILED should map to 500")
        void persistenceFailedMapsTo500() {
            PersistenceException ex = new PersistenceException("General failure");

            assertEquals(500, ex.getHttpStatus());
            assertEquals(ErrorCodes.Category.PERSISTENCE, ex.getErrorCode().getCategory());
        }

        @Test
        @DisplayName("DUPLICATE_RECORD should map to 409")
        void duplicateRecordMapsTo409() {
            PersistenceException ex = PersistenceException.duplicateKey("key-xyz");

            assertEquals(409, ex.getHttpStatus());
            assertEquals(ErrorCodes.Category.PERSISTENCE, ex.getErrorCode().getCategory());
        }

        @Test
        @DisplayName("DATA_VALIDATION_FAILED should map to 400")
        void dataValidationFailedMapsTo400() {
            PersistenceException ex = new PersistenceException(
                    ErrorCodes.DATA_VALIDATION_FAILED,
                    "Invalid data format"
            );

            assertEquals(400, ex.getHttpStatus());
            assertEquals(ErrorCodes.Category.PERSISTENCE, ex.getErrorCode().getCategory());
        }
    }

    @Nested
    @DisplayName("Category Tests")
    class CategoryTests {

        @Test
        @DisplayName("All persistence exceptions should have PERSISTENCE category")
        void persistenceExceptionsHavePersistenceCategory() {
            assertEquals(ErrorCodes.Category.PERSISTENCE,
                    new PersistenceException("error").getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.PERSISTENCE,
                    PersistenceException.duplicateKey("key").getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.PERSISTENCE,
                    PersistenceException.connectionFailed("db", new RuntimeException())
                            .getErrorCode().getCategory());
        }
    }

    @Nested
    @DisplayName("Edge Case Tests")
    class EdgeCaseTests {

        @Test
        @DisplayName("Should handle empty key in duplicateKey")
        void handleEmptyKey() {
            PersistenceException ex = PersistenceException.duplicateKey("");

            assertTrue(ex.getMessage().contains("''"));
        }

        @Test
        @DisplayName("Should handle null cause message")
        void handleNullCauseMessage() {
            Throwable cause = new RuntimeException((String) null);
            PersistenceException ex = PersistenceException.connectionFailed("MongoDB", cause);

            assertNotNull(ex.getMessage());
            assertSame(cause, ex.getCause());
        }
    }
}

