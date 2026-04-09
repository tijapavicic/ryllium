package com.example.ryllium.persister.api;

import com.example.ryllium.common.dto.DataRecordDto;
import com.example.ryllium.common.dto.PersistBatchRequest;
import com.example.ryllium.common.dto.PersistBatchResponse;
import com.example.ryllium.persister.service.PersistenceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit tests for {@link PersistController}.
 */
@WebMvcTest(PersistController.class)
class PersistControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private PersistenceService persistenceService;

    @Nested
    @DisplayName("POST /api/persist/batch")
    class PersistBatchTests {

        @Test
        @DisplayName("should persist batch and return counts")
        void persistBatch_ValidRequest_ReturnsCounts() throws Exception {
            when(persistenceService.bulkPersist(any()))
                    .thenReturn(new PersistBatchResponse(5, 0));

            PersistBatchRequest request = new PersistBatchRequest(
                    "job-123",
                    List.of(
                            new DataRecordDto("job-123", 1, Map.of("col1", "val1")),
                            new DataRecordDto("job-123", 2, Map.of("col1", "val2")),
                            new DataRecordDto("job-123", 3, Map.of("col1", "val3")),
                            new DataRecordDto("job-123", 4, Map.of("col1", "val4")),
                            new DataRecordDto("job-123", 5, Map.of("col1", "val5"))
                    )
            );

            mockMvc.perform(post("/api/persist/batch")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.persisted").value(5))
                    .andExpect(jsonPath("$.failed").value(0));

            verify(persistenceService).bulkPersist(any(PersistBatchRequest.class));
        }

        @Test
        @DisplayName("should report partial failures")
        void persistBatch_PartialFailure_ReportsFailedCount() throws Exception {
            when(persistenceService.bulkPersist(any()))
                    .thenReturn(new PersistBatchResponse(8, 2));

            PersistBatchRequest request = new PersistBatchRequest(
                    "job-456",
                    List.of(new DataRecordDto("job-456", 1, Map.of("col1", "val1")))
            );

            mockMvc.perform(post("/api/persist/batch")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.persisted").value(8))
                    .andExpect(jsonPath("$.failed").value(2));
        }

        @Test
        @DisplayName("should return 400 for missing jobId")
        void persistBatch_MissingJobId_Returns400() throws Exception {
            String invalidRequest = """
                {
                    "records": [
                        {"jobId": "job-1", "lineNumber": 1, "fields": {"col1": "val1"}}
                    ]
                }
                """;

            mockMvc.perform(post("/api/persist/batch")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidRequest))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 400 for empty records")
        void persistBatch_EmptyRecords_Returns400() throws Exception {
            String invalidRequest = """
                {
                    "jobId": "job-123",
                    "records": []
                }
                """;

            mockMvc.perform(post("/api/persist/batch")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidRequest))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should handle large batch")
        void persistBatch_LargeBatch_HandlesCorrectly() throws Exception {
            when(persistenceService.bulkPersist(any()))
                    .thenReturn(new PersistBatchResponse(500, 0));

            List<DataRecordDto> records = new java.util.ArrayList<>();
            for (int i = 1; i <= 500; i++) {
                records.add(new DataRecordDto("job-large", i, Map.of("col1", "val" + i)));
            }
            PersistBatchRequest request = new PersistBatchRequest("job-large", records);

            mockMvc.perform(post("/api/persist/batch")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.persisted").value(500));
        }
    }

    @Nested
    @DisplayName("DELETE /api/persist/job/{jobId}")
    class DeleteJobDataTests {

        @Test
        @DisplayName("should delete job data and return 204")
        void deleteJobData_ValidJobId_Returns204() throws Exception {
            doNothing().when(persistenceService).deleteByJobId(anyString());

            mockMvc.perform(delete("/api/persist/job/job-to-delete"))
                    .andExpect(status().isNoContent());

            verify(persistenceService).deleteByJobId("job-to-delete");
        }

        @Test
        @DisplayName("should handle non-existent job gracefully")
        void deleteJobData_NonExistentJob_Returns204() throws Exception {
            doNothing().when(persistenceService).deleteByJobId(anyString());

            mockMvc.perform(delete("/api/persist/job/non-existent-job"))
                    .andExpect(status().isNoContent());

            verify(persistenceService).deleteByJobId("non-existent-job");
        }
    }
}

