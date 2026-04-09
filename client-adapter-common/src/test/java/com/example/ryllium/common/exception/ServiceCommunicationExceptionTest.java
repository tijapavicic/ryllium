package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for ServiceCommunicationException.
 */
class ServiceCommunicationExceptionTest {

    @Nested
    @DisplayName("Constructor Tests")
    class ConstructorTests {

        @Test
        @DisplayName("Should create exception with service and message")
        void createWithServiceAndMessage() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "BatchProcessor",
                    "Service connection failed"
            );

            assertEquals(ErrorCodes.SERVICE_UNAVAILABLE, ex.getErrorCode());
            assertEquals("BatchProcessor", ex.getDownstreamService());
            assertEquals("Service connection failed", ex.getMessage());
            assertEquals(0, ex.getDownstreamStatus());
            assertNull(ex.getDownstreamErrorCode());
        }

        @Test
        @DisplayName("Should create exception with service, message and cause")
        void createWithServiceMessageAndCause() {
            Throwable cause = new RuntimeException("Connection refused");
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "DataPersister",
                    "Unable to persist data",
                    cause
            );

            assertEquals(ErrorCodes.SERVICE_UNAVAILABLE, ex.getErrorCode());
            assertEquals("DataPersister", ex.getDownstreamService());
            assertEquals("Unable to persist data", ex.getMessage());
            assertSame(cause, ex.getCause());
        }

        @Test
        @DisplayName("Should create exception with full downstream info for 5xx errors")
        void createWith5xxDownstreamError() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "ExternalApi",
                    500,
                    "EXTERNAL_SERVER_ERROR",
                    "Downstream server crashed"
            );

            assertEquals("ExternalApi", ex.getDownstreamService());
            assertEquals(500, ex.getDownstreamStatus());
            assertEquals("EXTERNAL_SERVER_ERROR", ex.getDownstreamErrorCode());
            assertEquals("Downstream server crashed", ex.getMessage());
            assertEquals(ErrorCodes.SERVICE_UNAVAILABLE, ex.getErrorCode());
            assertEquals(502, ex.getHttpStatus()); // 5xx maps to 502
        }

        @Test
        @DisplayName("Should create exception with full downstream info for 4xx errors")
        void createWith4xxDownstreamError() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "ValidationService",
                    400,
                    "VALIDATION_ERROR",
                    "Invalid request data"
            );

            assertEquals("ValidationService", ex.getDownstreamService());
            assertEquals(400, ex.getDownstreamStatus());
            assertEquals("VALIDATION_ERROR", ex.getDownstreamErrorCode());
            assertEquals(ErrorCodes.DOWNSTREAM_ERROR, ex.getErrorCode());
            assertEquals(400, ex.getHttpStatus()); // 4xx maps to 400
        }
    }

    @Nested
    @DisplayName("Factory Method Tests")
    class FactoryMethodTests {

        @Test
        @DisplayName("timeout should create SERVICE_TIMEOUT exception")
        void timeoutFactory() {
            ServiceCommunicationException ex = ServiceCommunicationException.timeout("SlowService");

            assertEquals(ErrorCodes.SERVICE_TIMEOUT, ex.getErrorCode());
            assertEquals("SlowService", ex.getDownstreamService());
            assertTrue(ex.getMessage().contains("Timeout"));
            assertTrue(ex.getMessage().contains("SlowService"));
        }

        @Test
        @DisplayName("unavailable should create SERVICE_UNAVAILABLE exception")
        void unavailableFactory() {
            ServiceCommunicationException ex = ServiceCommunicationException.unavailable("OfflineService");

            assertEquals(ErrorCodes.SERVICE_UNAVAILABLE, ex.getErrorCode());
            assertEquals("OfflineService", ex.getDownstreamService());
            assertTrue(ex.getMessage().contains("OfflineService"));
            assertTrue(ex.getMessage().contains("unavailable"));
        }
    }

    @Nested
    @DisplayName("HTTP Status Mapping Tests")
    class HttpStatusMappingTests {

        @ParameterizedTest
        @CsvSource({
                "500, 502",
                "501, 502",
                "502, 502",
                "503, 502",
                "504, 502",
                "400, 400",
                "401, 400",
                "403, 400",
                "404, 400",
                "422, 400"
        })
        @DisplayName("Should map downstream status to correct response status")
        void mapDownstreamStatusToResponseStatus(int downstreamStatus, int expectedResponseStatus) {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "TestService",
                    downstreamStatus,
                    "ERROR_CODE",
                    "Test message"
            );

            assertEquals(expectedResponseStatus, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should return 502 for zero downstream status")
        void handleZeroDownstreamStatus() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "TestService",
                    "Connection failed"
            );

            assertEquals(502, ex.getHttpStatus());
        }

        @Test
        @DisplayName("Should return 502 for status below 400")
        void handleLowDownstreamStatus() {
            // Edge case: status code 399 (below 400)
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "TestService",
                    399,
                    "ERROR",
                    "Unexpected status"
            );

            // Status below 400 doesn't trigger either condition in getHttpStatus()
            assertEquals(502, ex.getHttpStatus());
        }
    }

    @Nested
    @DisplayName("Error Code Mapping Tests")
    class ErrorCodeMappingTests {

        @Test
        @DisplayName("Should map 5xx downstream status to SERVICE_UNAVAILABLE")
        void map5xxToServiceUnavailable() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "TestService", 500, "ERROR", "Error"
            );
            assertEquals(ErrorCodes.SERVICE_UNAVAILABLE, ex.getErrorCode());

            ex = new ServiceCommunicationException(
                    "TestService", 503, "ERROR", "Error"
            );
            assertEquals(ErrorCodes.SERVICE_UNAVAILABLE, ex.getErrorCode());
        }

        @Test
        @DisplayName("Should map 4xx downstream status to DOWNSTREAM_ERROR")
        void map4xxToDownstreamError() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "TestService", 400, "ERROR", "Error"
            );
            assertEquals(ErrorCodes.DOWNSTREAM_ERROR, ex.getErrorCode());

            ex = new ServiceCommunicationException(
                    "TestService", 404, "ERROR", "Error"
            );
            assertEquals(ErrorCodes.DOWNSTREAM_ERROR, ex.getErrorCode());
        }
    }

    @Nested
    @DisplayName("Category Tests")
    class CategoryTests {

        @Test
        @DisplayName("All service communication exceptions should have SERVICE category")
        void serviceExceptionsHaveServiceCategory() {
            assertEquals(ErrorCodes.Category.SERVICE,
                    ServiceCommunicationException.timeout("svc").getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.SERVICE,
                    ServiceCommunicationException.unavailable("svc").getErrorCode().getCategory());
            assertEquals(ErrorCodes.Category.SERVICE,
                    new ServiceCommunicationException("svc", "msg").getErrorCode().getCategory());
        }
    }

    @Nested
    @DisplayName("Accessor Tests")
    class AccessorTests {

        @Test
        @DisplayName("Should return all downstream information correctly")
        void returnDownstreamInfo() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "ApiService",
                    503,
                    "SERVICE_OVERLOADED",
                    "Rate limit exceeded"
            );

            assertEquals("ApiService", ex.getDownstreamService());
            assertEquals(503, ex.getDownstreamStatus());
            assertEquals("SERVICE_OVERLOADED", ex.getDownstreamErrorCode());
            assertEquals("Rate limit exceeded", ex.getMessage());
        }
    }

    @Nested
    @DisplayName("Edge Case Tests")
    class EdgeCaseTests {

        @Test
        @DisplayName("Should handle empty service name")
        void handleEmptyServiceName() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "",
                    "No service specified"
            );

            assertEquals("", ex.getDownstreamService());
        }

        @Test
        @DisplayName("Should handle null downstream error code")
        void handleNullDownstreamErrorCode() {
            ServiceCommunicationException ex = new ServiceCommunicationException(
                    "Service",
                    500,
                    null,
                    "Error without code"
            );

            assertNull(ex.getDownstreamErrorCode());
        }

        @Test
        @DisplayName("timeout factory should override error code")
        void timeoutOverridesErrorCode() {
            ServiceCommunicationException ex = ServiceCommunicationException.timeout("SlowService");

            // The timeout factory creates an anonymous subclass that overrides getErrorCode()
            assertEquals(ErrorCodes.SERVICE_TIMEOUT, ex.getErrorCode());
            assertEquals(504, ex.getErrorCode().getStatusCode());
        }
    }
}

