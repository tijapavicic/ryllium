package com.example.ryllium.batch.job;

import com.example.ryllium.common.client.DataPersisterClient;
import com.example.ryllium.common.dto.DataRecordDto;
import com.example.ryllium.common.dto.PersistBatchRequest;
import com.example.ryllium.common.dto.PersistBatchResponse;
import com.example.ryllium.common.exception.BatchJobException;
import com.example.ryllium.common.exception.ServiceCommunicationException;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.item.Chunk;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link RecordPersistingWriter}.
 * Tests error handling and communication with data-persister.
 */
@ExtendWith(MockitoExtension.class)
class RecordPersistingWriterTest {

    private static final String JOB_ID = "test-job-123";

    @Mock
    private DataPersisterClient dataPersisterClient;

    @InjectMocks
    private RecordPersistingWriter writer;

    @Captor
    private ArgumentCaptor<PersistBatchRequest> requestCaptor;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(writer, "jobId", JOB_ID);
    }

    private Chunk<DataRecordDto> createChunk(int size) {
        List<DataRecordDto> records = new java.util.ArrayList<>();
        for (int i = 0; i < size; i++) {
            records.add(new DataRecordDto(JOB_ID, i + 1, Map.of("col1", "value" + i)));
        }
        return new Chunk<>(records);
    }

    private Request createFakeRequest() {
        return Request.create(Request.HttpMethod.POST, "http://localhost:8082/api/persist/batch",
                Collections.emptyMap(), null, StandardCharsets.UTF_8, new RequestTemplate());
    }

    @Nested
    @DisplayName("Successful Write Operations")
    class SuccessfulWriteOperations {

        @Test
        @DisplayName("should send records to data persister")
        void write_ValidChunk_SendsToPersister() throws Exception {
            when(dataPersisterClient.persistBatch(any()))
                    .thenReturn(new PersistBatchResponse(2, 0));

            List<DataRecordDto> records = List.of(
                    new DataRecordDto(JOB_ID, 1, Map.of("col1", "val1")),
                    new DataRecordDto(JOB_ID, 2, Map.of("col1", "val2"))
            );
            Chunk<DataRecordDto> chunk = new Chunk<>(records);

            writer.write(chunk);

            verify(dataPersisterClient).persistBatch(requestCaptor.capture());
            PersistBatchRequest request = requestCaptor.getValue();

            assertThat(request.jobId()).isEqualTo(JOB_ID);
            assertThat(request.records()).hasSize(2);
        }

        @Test
        @DisplayName("should include all records from chunk")
        void write_MultipleRecords_IncludesAll() throws Exception {
            when(dataPersisterClient.persistBatch(any()))
                    .thenReturn(new PersistBatchResponse(5, 0));

            Chunk<DataRecordDto> chunk = createChunk(5);
            writer.write(chunk);

            verify(dataPersisterClient).persistBatch(requestCaptor.capture());
            assertThat(requestCaptor.getValue().records()).hasSize(5);
        }
    }

    @Nested
    @DisplayName("Partial Write Failure Handling - Error Propagation")
    class PartialWriteFailureHandling {

        @Test
        @DisplayName("should continue when some records persist successfully")
        void write_PartialFailure_ContinuesWithWarning() throws Exception {
            when(dataPersisterClient.persistBatch(any()))
                    .thenReturn(new PersistBatchResponse(7, 3));

            Chunk<DataRecordDto> chunk = createChunk(10);
            writer.write(chunk); // Should not throw

            verify(dataPersisterClient).persistBatch(any());
        }

        @Test
        @DisplayName("should throw BatchJobException when all records fail")
        void write_AllFailed_ThrowsBatchJobException() {
            when(dataPersisterClient.persistBatch(any()))
                    .thenReturn(new PersistBatchResponse(0, 5));

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .isInstanceOf(BatchJobException.class)
                    .hasMessageContaining("failed to persist");
        }
    }

    @Nested
    @DisplayName("Service Unavailable Handling - Error Propagation")
    class ServiceUnavailableHandling {

        @Test
        @DisplayName("should throw ServiceCommunicationException for 503 response")
        void write_ServiceUnavailable_ThrowsServiceCommunicationException() {
            FeignException.ServiceUnavailable ex = new FeignException.ServiceUnavailable(
                    "Service Unavailable", createFakeRequest(), null, null);
            when(dataPersisterClient.persistBatch(any())).thenThrow(ex);

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .isInstanceOf(ServiceCommunicationException.class)
                    .hasMessageContaining("data-persister")
                    .hasMessageContaining("unavailable");
        }

        @Test
        @DisplayName("should use SERVICE_UNAVAILABLE error code")
        void write_ServiceUnavailable_UsesCorrectErrorCode() {
            FeignException.ServiceUnavailable ex = new FeignException.ServiceUnavailable(
                    "Service Unavailable", createFakeRequest(), null, null);
            when(dataPersisterClient.persistBatch(any())).thenThrow(ex);

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .isInstanceOf(ServiceCommunicationException.class)
                    .satisfies(e -> {
                        ServiceCommunicationException sce = (ServiceCommunicationException) e;
                        assertThat(sce.getErrorCodeName()).isEqualTo("SERVICE_UNAVAILABLE");
                    });
        }
    }

    @Nested
    @DisplayName("Timeout Handling - Error Propagation")
    class TimeoutHandling {

        @Test
        @DisplayName("should throw ServiceCommunicationException for gateway timeout")
        void write_GatewayTimeout_ThrowsServiceCommunicationException() {
            FeignException.GatewayTimeout ex = new FeignException.GatewayTimeout(
                    "Gateway Timeout", createFakeRequest(), null, null);
            when(dataPersisterClient.persistBatch(any())).thenThrow(ex);

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .isInstanceOf(ServiceCommunicationException.class)
                    .hasMessageContaining("data-persister");
        }

        @Test
        @DisplayName("should use SERVICE_TIMEOUT error code for gateway timeout")
        void write_GatewayTimeout_UsesCorrectErrorCode() {
            FeignException.GatewayTimeout ex = new FeignException.GatewayTimeout(
                    "Gateway Timeout", createFakeRequest(), null, null);
            when(dataPersisterClient.persistBatch(any())).thenThrow(ex);

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .isInstanceOf(ServiceCommunicationException.class)
                    .satisfies(e -> {
                        ServiceCommunicationException sce = (ServiceCommunicationException) e;
                        // GatewayTimeout maps to SERVICE_TIMEOUT error code
                        assertThat(sce.getErrorCodeName()).isEqualTo("SERVICE_TIMEOUT");
                    });
        }
    }

    @Nested
    @DisplayName("Connection Error Handling - Error Propagation")
    class ConnectionErrorHandling {

        @Test
        @DisplayName("should throw ServiceCommunicationException for connection refused")
        void write_ConnectionRefused_ThrowsServiceCommunicationException() {
            RuntimeException ex = new RuntimeException("Connection failed",
                    new ConnectException("Connection refused"));
            when(dataPersisterClient.persistBatch(any())).thenThrow(ex);

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .isInstanceOf(ServiceCommunicationException.class)
                    .hasMessageContaining("data-persister")
                    .hasMessageContaining("unavailable");
        }
    }

    @Nested
    @DisplayName("Feign Error Response Handling - Error Propagation")
    class FeignErrorResponseHandling {

        @Test
        @DisplayName("should extract error message from JSON response")
        void write_FeignWithJsonError_ExtractsMessage() {
            String errorJson = "{\"errorCode\":\"DUPLICATE_RECORD\",\"message\":\"Record already exists\"}";
            byte[] body = errorJson.getBytes(StandardCharsets.UTF_8);
            FeignException ex = new FeignException.Conflict("Conflict", createFakeRequest(), body, null);
            when(dataPersisterClient.persistBatch(any())).thenThrow(ex);

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .isInstanceOf(ServiceCommunicationException.class)
                    .hasMessageContaining("Record already exists");
        }

        @Test
        @DisplayName("should extract error code from JSON response")
        void write_FeignWithJsonError_ExtractsErrorCode() {
            String errorJson = "{\"errorCode\":\"DUPLICATE_RECORD\",\"message\":\"Duplicate\"}";
            byte[] body = errorJson.getBytes(StandardCharsets.UTF_8);
            FeignException ex = new FeignException.Conflict("Conflict", createFakeRequest(), body, null);
            when(dataPersisterClient.persistBatch(any())).thenThrow(ex);

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .isInstanceOf(ServiceCommunicationException.class)
                    .satisfies(e -> {
                        ServiceCommunicationException sce = (ServiceCommunicationException) e;
                        assertThat(sce.getDownstreamErrorCode()).isEqualTo("DUPLICATE_RECORD");
                    });
        }

        @Test
        @DisplayName("should include HTTP status in error message")
        void write_FeignError_IncludesHttpStatus() {
            FeignException ex = new FeignException.BadRequest("Bad Request", createFakeRequest(), null, null);
            when(dataPersisterClient.persistBatch(any())).thenThrow(ex);

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .isInstanceOf(ServiceCommunicationException.class)
                    .hasMessageContaining("HTTP 400");
        }

        @Test
        @DisplayName("should preserve downstream service info")
        void write_FeignError_PreservesDownstreamInfo() {
            FeignException ex = new FeignException.BadGateway("Bad Gateway", createFakeRequest(), null, null);
            when(dataPersisterClient.persistBatch(any())).thenThrow(ex);

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .isInstanceOf(ServiceCommunicationException.class)
                    .satisfies(e -> {
                        ServiceCommunicationException sce = (ServiceCommunicationException) e;
                        assertThat(sce.getDownstreamService()).isEqualTo("data-persister");
                        assertThat(sce.getDownstreamStatus()).isEqualTo(502);
                    });
        }
    }

    @Nested
    @DisplayName("Error Message Quality")
    class ErrorMessageQuality {

        @Test
        @DisplayName("should provide actionable message for service unavailable")
        void serviceUnavailable_MessageIsActionable() {
            FeignException.ServiceUnavailable ex = new FeignException.ServiceUnavailable(
                    "Service Unavailable", createFakeRequest(), null, null);
            when(dataPersisterClient.persistBatch(any())).thenThrow(ex);

            Chunk<DataRecordDto> chunk = createChunk(5);

            assertThatThrownBy(() -> writer.write(chunk))
                    .hasMessageContaining("data-persister")
                    .hasMessageContaining("unavailable");
        }
    }
}
