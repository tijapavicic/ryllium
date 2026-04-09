package com.example.ryllium.batch.job;

import com.example.ryllium.common.client.DataPersisterClient;
import com.example.ryllium.common.dto.DataRecordDto;
import com.example.ryllium.common.dto.PersistBatchRequest;
import com.example.ryllium.common.dto.PersistBatchResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.item.Chunk;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link RecordPersistingWriter}.
 */
@ExtendWith(MockitoExtension.class)
class RecordPersistingWriterTest {

    @Mock
    private DataPersisterClient dataPersisterClient;

    @InjectMocks
    private RecordPersistingWriter writer;

    @Captor
    private ArgumentCaptor<PersistBatchRequest> requestCaptor;

    @Test
    @DisplayName("should send records to data persister")
    void write_ValidChunk_SendsToPersister() throws Exception {
        // Set jobId via reflection (simulating @Value injection)
        ReflectionTestUtils.setField(writer, "jobId", "test-job-123");

        when(dataPersisterClient.persistBatch(any()))
                .thenReturn(new PersistBatchResponse(2, 0));

        List<DataRecordDto> records = List.of(
                new DataRecordDto("test-job-123", 1, Map.of("col1", "val1")),
                new DataRecordDto("test-job-123", 2, Map.of("col1", "val2"))
        );
        Chunk<DataRecordDto> chunk = new Chunk<>(records);

        writer.write(chunk);

        verify(dataPersisterClient).persistBatch(requestCaptor.capture());
        PersistBatchRequest request = requestCaptor.getValue();

        assertThat(request.jobId()).isEqualTo("test-job-123");
        assertThat(request.records()).hasSize(2);
    }

    @Test
    @DisplayName("should include all records from chunk")
    void write_MultipleRecords_IncludesAll() throws Exception {
        ReflectionTestUtils.setField(writer, "jobId", "job-456");

        when(dataPersisterClient.persistBatch(any()))
                .thenReturn(new PersistBatchResponse(5, 0));

        List<DataRecordDto> records = List.of(
                new DataRecordDto("job-456", 1, Map.of("name", "Alice")),
                new DataRecordDto("job-456", 2, Map.of("name", "Bob")),
                new DataRecordDto("job-456", 3, Map.of("name", "Charlie")),
                new DataRecordDto("job-456", 4, Map.of("name", "Diana")),
                new DataRecordDto("job-456", 5, Map.of("name", "Eve"))
        );
        Chunk<DataRecordDto> chunk = new Chunk<>(records);

        writer.write(chunk);

        verify(dataPersisterClient).persistBatch(requestCaptor.capture());
        assertThat(requestCaptor.getValue().records()).hasSize(5);
    }

    @Test
    @DisplayName("should handle empty chunk")
    void write_EmptyChunk_StillCallsPersister() throws Exception {
        ReflectionTestUtils.setField(writer, "jobId", "empty-job");

        when(dataPersisterClient.persistBatch(any()))
                .thenReturn(new PersistBatchResponse(0, 0));

        Chunk<DataRecordDto> emptyChunk = new Chunk<>(List.of());

        writer.write(emptyChunk);

        verify(dataPersisterClient).persistBatch(requestCaptor.capture());
        assertThat(requestCaptor.getValue().records()).isEmpty();
    }

    @Test
    @DisplayName("should propagate exception from persister")
    void write_PersisterFails_PropagatesException() {
        ReflectionTestUtils.setField(writer, "jobId", "failing-job");

        when(dataPersisterClient.persistBatch(any()))
                .thenThrow(new RuntimeException("Connection refused"));

        List<DataRecordDto> records = List.of(
                new DataRecordDto("failing-job", 1, Map.of("col", "val"))
        );
        Chunk<DataRecordDto> chunk = new Chunk<>(records);

        assertThatThrownBy(() -> writer.write(chunk))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Connection refused");
    }

    @Test
    @DisplayName("should preserve record data in request")
    void write_RecordWithFields_PreservesFields() throws Exception {
        ReflectionTestUtils.setField(writer, "jobId", "field-test");

        when(dataPersisterClient.persistBatch(any()))
                .thenReturn(new PersistBatchResponse(1, 0));

        Map<String, String> fields = Map.of(
                "firstName", "John",
                "lastName", "Doe",
                "email", "john@example.com",
                "amount", "99.99"
        );
        List<DataRecordDto> records = List.of(
                new DataRecordDto("field-test", 42, fields)
        );
        Chunk<DataRecordDto> chunk = new Chunk<>(records);

        writer.write(chunk);

        verify(dataPersisterClient).persistBatch(requestCaptor.capture());
        DataRecordDto sentRecord = requestCaptor.getValue().records().get(0);

        assertThat(sentRecord.lineNumber()).isEqualTo(42);
        assertThat(sentRecord.fields()).containsEntry("firstName", "John");
        assertThat(sentRecord.fields()).containsEntry("email", "john@example.com");
    }
}

