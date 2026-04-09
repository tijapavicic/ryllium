package com.example.ryllium.persister.service;

import com.example.ryllium.common.dto.DataRecordDto;
import com.example.ryllium.common.dto.PersistBatchRequest;
import com.example.ryllium.common.dto.PersistBatchResponse;
import com.example.ryllium.persister.model.DataRecord;
import com.example.ryllium.persister.repository.DataRecordRepository;
import com.mongodb.bulk.BulkWriteResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link PersistenceService}.
 */
@ExtendWith(MockitoExtension.class)
class PersistenceServiceTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private DataRecordRepository repository;

    @Mock
    private BulkOperations bulkOperations;

    @Mock
    private BulkWriteResult bulkWriteResult;

    @InjectMocks
    private PersistenceService service;

    @Nested
    @DisplayName("bulkPersist")
    class BulkPersistTests {

        @Test
        @DisplayName("should persist all records successfully")
        void bulkPersist_AllSuccess_ReturnsCorrectCounts() {
            when(mongoTemplate.bulkOps(eq(BulkOperations.BulkMode.UNORDERED), eq(DataRecord.class)))
                    .thenReturn(bulkOperations);
            when(bulkOperations.execute()).thenReturn(bulkWriteResult);
            when(bulkWriteResult.getInsertedCount()).thenReturn(3);

            PersistBatchRequest request = new PersistBatchRequest(
                    "job-123",
                    List.of(
                            new DataRecordDto("job-123", 1, Map.of("col1", "val1")),
                            new DataRecordDto("job-123", 2, Map.of("col1", "val2")),
                            new DataRecordDto("job-123", 3, Map.of("col1", "val3"))
                    )
            );

            PersistBatchResponse response = service.bulkPersist(request);

            assertThat(response.persisted()).isEqualTo(3);
            assertThat(response.failed()).isEqualTo(0);
            verify(bulkOperations, times(3)).insert(any(DataRecord.class));
            verify(bulkOperations).execute();
        }

        @Test
        @DisplayName("should handle partial failures")
        void bulkPersist_PartialFailure_ReportsFailedCount() {
            when(mongoTemplate.bulkOps(eq(BulkOperations.BulkMode.UNORDERED), eq(DataRecord.class)))
                    .thenReturn(bulkOperations);
            when(bulkOperations.execute()).thenReturn(bulkWriteResult);
            when(bulkWriteResult.getInsertedCount()).thenReturn(8);

            PersistBatchRequest request = new PersistBatchRequest(
                    "job-456",
                    createRecords("job-456", 10)
            );

            PersistBatchResponse response = service.bulkPersist(request);

            assertThat(response.persisted()).isEqualTo(8);
            assertThat(response.failed()).isEqualTo(2);
        }

        @Test
        @DisplayName("should handle complete failure gracefully")
        void bulkPersist_CompleteFailure_ReportsAllFailed() {
            when(mongoTemplate.bulkOps(eq(BulkOperations.BulkMode.UNORDERED), eq(DataRecord.class)))
                    .thenReturn(bulkOperations);
            when(bulkOperations.execute()).thenThrow(new RuntimeException("MongoDB unavailable"));

            PersistBatchRequest request = new PersistBatchRequest(
                    "job-789",
                    createRecords("job-789", 5)
            );

            PersistBatchResponse response = service.bulkPersist(request);

            assertThat(response.persisted()).isEqualTo(0);
            assertThat(response.failed()).isEqualTo(5);
        }

        @Test
        @DisplayName("should convert DTO to Document correctly")
        void bulkPersist_ConvertsFields_Correctly() {
            when(mongoTemplate.bulkOps(eq(BulkOperations.BulkMode.UNORDERED), eq(DataRecord.class)))
                    .thenReturn(bulkOperations);
            when(bulkOperations.execute()).thenReturn(bulkWriteResult);
            when(bulkWriteResult.getInsertedCount()).thenReturn(1);

            Map<String, String> fields = Map.of(
                    "firstName", "Alice",
                    "lastName", "Smith",
                    "email", "alice@example.com"
            );
            PersistBatchRequest request = new PersistBatchRequest(
                    "field-job",
                    List.of(new DataRecordDto("field-job", 42, fields))
            );

            service.bulkPersist(request);

            verify(bulkOperations).insert(argThat((DataRecord doc) ->
                    doc.getJobId().equals("field-job") &&
                    doc.getLineNumber() == 42 &&
                    doc.getFields().get("firstName").equals("Alice") &&
                    doc.getFields().get("email").equals("alice@example.com")
            ));
        }

        @Test
        @DisplayName("should handle empty record list")
        void bulkPersist_EmptyRecords_ReturnsZeroCounts() {
            when(mongoTemplate.bulkOps(eq(BulkOperations.BulkMode.UNORDERED), eq(DataRecord.class)))
                    .thenReturn(bulkOperations);
            when(bulkOperations.execute()).thenReturn(bulkWriteResult);
            when(bulkWriteResult.getInsertedCount()).thenReturn(0);

            PersistBatchRequest request = new PersistBatchRequest("empty-job", List.of());

            PersistBatchResponse response = service.bulkPersist(request);

            assertThat(response.persisted()).isEqualTo(0);
            assertThat(response.failed()).isEqualTo(0);
        }

        @Test
        @DisplayName("should use UNORDERED bulk mode")
        void bulkPersist_UsesUnorderedMode() {
            when(mongoTemplate.bulkOps(eq(BulkOperations.BulkMode.UNORDERED), eq(DataRecord.class)))
                    .thenReturn(bulkOperations);
            when(bulkOperations.execute()).thenReturn(bulkWriteResult);
            when(bulkWriteResult.getInsertedCount()).thenReturn(1);

            PersistBatchRequest request = new PersistBatchRequest(
                    "mode-test",
                    createRecords("mode-test", 1)
            );

            service.bulkPersist(request);

            verify(mongoTemplate).bulkOps(BulkOperations.BulkMode.UNORDERED, DataRecord.class);
        }
    }

    @Nested
    @DisplayName("deleteByJobId")
    class DeleteByJobIdTests {

        @Test
        @DisplayName("should call repository to delete by jobId")
        void deleteByJobId_ValidJobId_CallsRepository() {
            doNothing().when(repository).deleteAllByJobId(anyString());

            service.deleteByJobId("job-to-delete");

            verify(repository).deleteAllByJobId("job-to-delete");
        }

        @Test
        @DisplayName("should handle non-existent job gracefully")
        void deleteByJobId_NonExistentJob_DoesNotThrow() {
            doNothing().when(repository).deleteAllByJobId(anyString());

            // Should not throw
            service.deleteByJobId("non-existent");

            verify(repository).deleteAllByJobId("non-existent");
        }
    }

    // Helper method to create test records
    private List<DataRecordDto> createRecords(String jobId, int count) {
        return java.util.stream.IntStream.rangeClosed(1, count)
                .mapToObj(i -> new DataRecordDto(jobId, i, Map.of("col1", "val" + i)))
                .toList();
    }
}

