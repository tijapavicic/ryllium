package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for BatchJobException.
 */
class BatchJobExceptionTest {

    @Nested
    @DisplayName("Constructor Tests")
    class ConstructorTests {

        @Test
        @DisplayName("Should create exception with message only")
        void createWithMessageOnly() {
            BatchJobException ex = new BatchJobException("Job failed to start");

            assertEquals(ErrorCodes.JOB_START_FAILED, ex.getErrorCode());
            assertEquals("Job failed to start", ex.getMessage());
            assertNull(ex.getJobId());
        }

        @Test
        @DisplayName("Should create exception with jobId and message")
        void createWithJobIdAndMessage() {
            BatchJobException ex = new BatchJobException("job-123", "Job execution failed");

            assertEquals(ErrorCodes.JOB_START_FAILED, ex.getErrorCode());
            assertEquals("job-123", ex.getJobId());
            assertEquals("Job execution failed", ex.getMessage());
        }

        @Test
        @DisplayName("Should create exception with errorCode and message")
        void createWithErrorCodeAndMessage() {
            BatchJobException ex = new BatchJobException(
                    ErrorCodes.JOB_ALREADY_RUNNING,
                    "Cannot restart running job"
            );

            assertEquals(ErrorCodes.JOB_ALREADY_RUNNING, ex.getErrorCode());
            assertEquals("Cannot restart running job", ex.getMessage());
            assertNull(ex.getJobId());
        }

        @Test
        @DisplayName("Should create exception with errorCode, jobId and message")
        void createWithErrorCodeJobIdAndMessage() {
            BatchJobException ex = new BatchJobException(
                    ErrorCodes.JOB_NOT_FOUND,
                    "job-456",
                    "Job not found"
            );

            assertEquals(ErrorCodes.JOB_NOT_FOUND, ex.getErrorCode());
            assertEquals("job-456", ex.getJobId());
            assertEquals("Job not found", ex.getMessage());
        }

        @Test
        @DisplayName("Should create exception with message and cause")
        void createWithMessageAndCause() {
            Throwable cause = new RuntimeException("Database connection lost");
            BatchJobException ex = new BatchJobException("Job failed", cause);

            assertEquals(ErrorCodes.JOB_START_FAILED, ex.getErrorCode());
            assertEquals("Job failed", ex.getMessage());
            assertSame(cause, ex.getCause());
        }

        @Test
        @DisplayName("Should create exception with jobId, message and cause")
        void createWithJobIdMessageAndCause() {
            Throwable cause = new IllegalStateException("Invalid state");
            BatchJobException ex = new BatchJobException("job-789", "Job execution error", cause);

            assertEquals(ErrorCodes.JOB_START_FAILED, ex.getErrorCode());
            assertEquals("job-789", ex.getJobId());
            assertEquals("Job execution error", ex.getMessage());
            assertSame(cause, ex.getCause());
        }
    }

    @Nested
    @DisplayName("Factory Method Tests")
    class FactoryMethodTests {

        @Test
        @DisplayName("notFound should create JOB_NOT_FOUND exception")
        void notFoundFactory() {
            BatchJobException ex = BatchJobException.notFound("batch-job-abc");

            assertEquals(ErrorCodes.JOB_NOT_FOUND, ex.getErrorCode());
            assertEquals("batch-job-abc", ex.getJobId());
            assertTrue(ex.getMessage().contains("batch-job-abc"));
            assertTrue(ex.getMessage().contains("not found"));
            assertEquals(404, ex.getHttpStatus());
        }

        @Test
        @DisplayName("alreadyRunning should create JOB_ALREADY_RUNNING exception")
        void alreadyRunningFactory() {
            BatchJobException ex = BatchJobException.alreadyRunning("running-job");

            assertEquals(ErrorCodes.JOB_ALREADY_RUNNING, ex.getErrorCode());
            assertEquals("running-job", ex.getJobId());
            assertTrue(ex.getMessage().contains("running-job"));
            assertTrue(ex.getMessage().contains("already running"));
            assertEquals(409, ex.getHttpStatus());
        }

        @Test
        @DisplayName("startFailed should create exception with cause")
        void startFailedFactory() {
            RuntimeException cause = new RuntimeException("No resources available");
            BatchJobException ex = BatchJobException.startFailed("failing-job", cause);

            assertEquals(ErrorCodes.JOB_START_FAILED, ex.getErrorCode());
            assertEquals("failing-job", ex.getJobId());
            assertTrue(ex.getMessage().contains("failing-job"));
            assertTrue(ex.getMessage().contains("No resources available"));
            assertSame(cause, ex.getCause());
            assertEquals(500, ex.getHttpStatus());
        }

        @Test
        @DisplayName("csvParseError should create CSV_PARSE_ERROR exception")
        void csvParseErrorFactory() {
            BatchJobException ex = BatchJobException.csvParseError(
                    "csv-job",
                    42,
                    "Invalid date format"
            );

            assertEquals(ErrorCodes.CSV_PARSE_ERROR, ex.getErrorCode());
            assertEquals("csv-job", ex.getJobId());
            assertTrue(ex.getMessage().contains("line 42"));
            assertTrue(ex.getMessage().contains("Invalid date format"));
            assertEquals(400, ex.getHttpStatus());
        }
    }

    @Nested
    @DisplayName("HTTP Status Mapping Tests")
    class HttpStatusMappingTests {

        @ParameterizedTest
        @CsvSource({
                "JOB_START_FAILED, 500",
                "JOB_NOT_FOUND, 404",
                "JOB_ALREADY_RUNNING, 409",
                "CSV_PARSE_ERROR, 400",
                "UNSUPPORTED_FILE_FORMAT, 400"
        })
        @DisplayName("Should map error codes to correct HTTP status")
        void mapErrorCodeToHttpStatus(String errorCodeName, int expectedStatus) {
            ErrorCodes errorCode = ErrorCodes.valueOf(errorCodeName);
            BatchJobException ex = new BatchJobException(errorCode, "Test message");

            assertEquals(expectedStatus, ex.getHttpStatus());
        }
    }

    @Nested
    @DisplayName("Category Tests")
    class CategoryTests {

        @Test
        @DisplayName("All batch job exceptions should have BATCH category")
        void batchExceptionsHaveBatchCategory() {
            assertEquals(ErrorCodes.Category.BATCH,
                    BatchJobException.notFound("test").getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.BATCH,
                    BatchJobException.alreadyRunning("test").getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.BATCH,
                    BatchJobException.csvParseError("test", 1, "error").getErrorCode().getCategory());
        }
    }

    @Nested
    @DisplayName("Edge Case Tests")
    class EdgeCaseTests {

        @Test
        @DisplayName("Should handle empty job ID")
        void handleEmptyJobId() {
            BatchJobException ex = new BatchJobException("", "Empty job ID");

            assertEquals("", ex.getJobId());
        }

        @Test
        @DisplayName("Should handle very long error message")
        void handleLongErrorMessage() {
            String longMessage = "x".repeat(1000);
            BatchJobException ex = new BatchJobException("job-id", longMessage);

            assertEquals(longMessage, ex.getMessage());
        }

        @Test
        @DisplayName("Should handle line number 0")
        void handleLineNumberZero() {
            BatchJobException ex = BatchJobException.csvParseError("job", 0, "Header error");

            assertTrue(ex.getMessage().contains("line 0"));
        }

        @Test
        @DisplayName("Should handle negative line number")
        void handleNegativeLineNumber() {
            BatchJobException ex = BatchJobException.csvParseError("job", -1, "Unknown position");

            assertTrue(ex.getMessage().contains("line -1"));
        }
    }
}

