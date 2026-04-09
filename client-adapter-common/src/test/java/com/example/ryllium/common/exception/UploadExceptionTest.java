package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for UploadException.
 */
class UploadExceptionTest {

    @Nested
    @DisplayName("Constructor Tests")
    class ConstructorTests {

        @Test
        @DisplayName("Should create exception with message only")
        void createWithMessageOnly() {
            UploadException ex = new UploadException("Upload failed");

            assertEquals(ErrorCodes.CHUNK_FORWARD_FAILED, ex.getErrorCode());
            assertEquals("Upload failed", ex.getMessage());
            assertNull(ex.getUploadId());
        }

        @Test
        @DisplayName("Should create exception with uploadId and message")
        void createWithUploadIdAndMessage() {
            UploadException ex = new UploadException("upload-123", "Chunk upload failed");

            assertEquals(ErrorCodes.CHUNK_FORWARD_FAILED, ex.getErrorCode());
            assertEquals("upload-123", ex.getUploadId());
            assertEquals("Chunk upload failed", ex.getMessage());
        }

        @Test
        @DisplayName("Should create exception with errorCode and message")
        void createWithErrorCodeAndMessage() {
            UploadException ex = new UploadException(ErrorCodes.FILE_TOO_LARGE, "File exceeds limit");

            assertEquals(ErrorCodes.FILE_TOO_LARGE, ex.getErrorCode());
            assertEquals("File exceeds limit", ex.getMessage());
            assertNull(ex.getUploadId());
        }

        @Test
        @DisplayName("Should create exception with errorCode, uploadId and message")
        void createWithErrorCodeUploadIdAndMessage() {
            UploadException ex = new UploadException(
                    ErrorCodes.INVALID_CHUNK_INDEX,
                    "upload-456",
                    "Chunk out of order"
            );

            assertEquals(ErrorCodes.INVALID_CHUNK_INDEX, ex.getErrorCode());
            assertEquals("upload-456", ex.getUploadId());
            assertEquals("Chunk out of order", ex.getMessage());
        }

        @Test
        @DisplayName("Should create exception with cause")
        void createWithCause() {
            Throwable cause = new RuntimeException("Network error");
            UploadException ex = new UploadException(
                    ErrorCodes.CHUNK_FORWARD_FAILED,
                    "Failed to forward chunk",
                    cause
            );

            assertEquals(ErrorCodes.CHUNK_FORWARD_FAILED, ex.getErrorCode());
            assertSame(cause, ex.getCause());
        }
    }

    @Nested
    @DisplayName("Factory Method Tests")
    class FactoryMethodTests {

        @Test
        @DisplayName("notFound should create UPLOAD_NOT_FOUND exception")
        void notFoundFactory() {
            UploadException ex = UploadException.notFound("upload-abc");

            assertEquals(ErrorCodes.UPLOAD_NOT_FOUND, ex.getErrorCode());
            assertEquals("upload-abc", ex.getUploadId());
            assertTrue(ex.getMessage().contains("upload-abc"));
            assertTrue(ex.getMessage().contains("not found"));
            assertEquals(404, ex.getHttpStatus());
        }

        @Test
        @DisplayName("fileTooLarge should create FILE_TOO_LARGE exception")
        void fileTooLargeFactory() {
            UploadException ex = UploadException.fileTooLarge(150_000_000L, 100_000_000L);

            assertEquals(ErrorCodes.FILE_TOO_LARGE, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("150000000"));
            assertTrue(ex.getMessage().contains("100000000"));
            assertEquals(400, ex.getHttpStatus());
        }

        @Test
        @DisplayName("invalidChunkIndex should create INVALID_CHUNK_INDEX exception")
        void invalidChunkIndexFactory() {
            UploadException ex = UploadException.invalidChunkIndex("upload-xyz", 5, 7);

            assertEquals(ErrorCodes.INVALID_CHUNK_INDEX, ex.getErrorCode());
            assertEquals("upload-xyz", ex.getUploadId());
            assertTrue(ex.getMessage().contains("Expected chunk 5"));
            assertTrue(ex.getMessage().contains("received 7"));
            assertEquals(400, ex.getHttpStatus());
        }

        @Test
        @DisplayName("alreadyFinalized should create UPLOAD_ALREADY_FINALIZED exception")
        void alreadyFinalizedFactory() {
            UploadException ex = UploadException.alreadyFinalized("upload-done");

            assertEquals(ErrorCodes.UPLOAD_ALREADY_FINALIZED, ex.getErrorCode());
            assertEquals("upload-done", ex.getUploadId());
            assertTrue(ex.getMessage().contains("upload-done"));
            assertTrue(ex.getMessage().contains("finalized"));
            assertEquals(409, ex.getHttpStatus());
        }

        @Test
        @DisplayName("chunkForwardFailed should create CHUNK_FORWARD_FAILED exception with cause")
        void chunkForwardFailedFactory() {
            RuntimeException cause = new RuntimeException("Connection refused");
            UploadException ex = UploadException.chunkForwardFailed("upload-fail", cause);

            assertEquals(ErrorCodes.CHUNK_FORWARD_FAILED, ex.getErrorCode());
            assertTrue(ex.getMessage().contains("upload-fail"));
            assertTrue(ex.getMessage().contains("Connection refused"));
            assertSame(cause, ex.getCause());
            assertEquals(500, ex.getHttpStatus());
        }
    }

    @Nested
    @DisplayName("HTTP Status Mapping Tests")
    class HttpStatusMappingTests {

        @ParameterizedTest
        @CsvSource({
                "UPLOAD_NOT_FOUND, 404",
                "FILE_TOO_LARGE, 400",
                "INVALID_CHUNK_INDEX, 400",
                "UPLOAD_ALREADY_FINALIZED, 409",
                "CHUNK_FORWARD_FAILED, 500"
        })
        @DisplayName("Should map error codes to correct HTTP status")
        void mapErrorCodeToHttpStatus(String errorCodeName, int expectedStatus) {
            ErrorCodes errorCode = ErrorCodes.valueOf(errorCodeName);
            UploadException ex = new UploadException(errorCode, "Test message");

            assertEquals(expectedStatus, ex.getHttpStatus());
        }
    }

    @Nested
    @DisplayName("Category Tests")
    class CategoryTests {

        @Test
        @DisplayName("All upload exceptions should have UPLOAD category")
        void uploadExceptionsHaveUploadCategory() {
            assertEquals(ErrorCodes.Category.UPLOAD,
                    UploadException.notFound("test").getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.UPLOAD,
                    UploadException.fileTooLarge(100, 50).getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.UPLOAD,
                    UploadException.invalidChunkIndex("test", 1, 2).getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.UPLOAD,
                    UploadException.alreadyFinalized("test").getErrorCode().getCategory());
        }
    }
}

