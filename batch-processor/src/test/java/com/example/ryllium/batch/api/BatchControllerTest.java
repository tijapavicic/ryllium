package com.example.ryllium.batch.api;

import com.example.ryllium.batch.service.BatchJobService;
import com.example.ryllium.batch.service.UploadStorageService;
import com.example.ryllium.common.dto.JobStatusDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit tests for {@link BatchController}.
 */
@WebMvcTest(BatchController.class)
class BatchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UploadStorageService uploadStorageService;

    @MockBean
    private BatchJobService batchJobService;

    @Nested
    @DisplayName("POST /api/batch/chunk/{uploadId}")
    class UploadChunkTests {

        @Test
        @DisplayName("should accept and store chunk data")
        void uploadChunk_ValidChunk_Returns202() throws Exception {
            doNothing().when(uploadStorageService).appendChunk(anyString(), any());

            byte[] chunkData = "id,name,value\n1,test,100\n2,test2,200".getBytes();

            mockMvc.perform(post("/api/batch/chunk/upload-123")
                            .param("chunkIndex", "0")
                            .contentType(MediaType.APPLICATION_OCTET_STREAM)
                            .content(chunkData))
                    .andExpect(status().isAccepted());

            verify(uploadStorageService).appendChunk(eq("upload-123"), any());
        }

        @Test
        @DisplayName("should handle multiple chunks for same upload")
        void uploadChunk_MultipleChunks_AllAccepted() throws Exception {
            doNothing().when(uploadStorageService).appendChunk(anyString(), any());

            for (int i = 0; i < 3; i++) {
                mockMvc.perform(post("/api/batch/chunk/upload-456")
                                .param("chunkIndex", String.valueOf(i))
                                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                                .content(("chunk-" + i).getBytes()))
                        .andExpect(status().isAccepted());
            }

            verify(uploadStorageService, times(3)).appendChunk(eq("upload-456"), any());
        }
    }

    @Nested
    @DisplayName("POST /api/batch/finalize/{uploadId}")
    class FinalizeTests {

        @Test
        @DisplayName("should launch batch job and return status")
        void finalizeUpload_ValidRequest_LaunchesJob() throws Exception {
            JobStatusDto mockStatus = new JobStatusDto(
                    "upload-123", 1L, "STARTING", 0, 0, 0, 0, null,
                    Instant.now(), null
            );
            when(batchJobService.finalizeAndLaunch(anyString(), anyString(), anyLong()))
                    .thenReturn(mockStatus);

            mockMvc.perform(post("/api/batch/finalize/upload-123")
                            .param("filename", "test.csv")
                            .param("totalBytes", "10000"))
                    .andExpect(status().isAccepted())
                    .andExpect(jsonPath("$.jobId").value("upload-123"))
                    .andExpect(jsonPath("$.status").value("STARTING"));

            verify(batchJobService).finalizeAndLaunch("upload-123", "test.csv", 10000L);
        }

        @Test
        @DisplayName("should return NOT_FOUND status when file missing")
        void finalizeUpload_MissingFile_ReturnsNotFound() throws Exception {
            JobStatusDto mockStatus = new JobStatusDto(
                    "missing-upload", null, "NOT_FOUND", 0, 0, 0, 0,
                    "No uploaded file found", null, null
            );
            when(batchJobService.finalizeAndLaunch(anyString(), anyString(), anyLong()))
                    .thenReturn(mockStatus);

            mockMvc.perform(post("/api/batch/finalize/missing-upload")
                            .param("filename", "test.csv")
                            .param("totalBytes", "1000"))
                    .andExpect(status().isAccepted())
                    .andExpect(jsonPath("$.status").value("NOT_FOUND"))
                    .andExpect(jsonPath("$.errorMessage").isNotEmpty());
        }

        @Test
        @DisplayName("should return 400 for missing required parameters")
        void finalizeUpload_MissingParams_Returns400() throws Exception {
            mockMvc.perform(post("/api/batch/finalize/upload-123"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("GET /api/batch/status/{jobId}")
    class StatusTests {

        @Test
        @DisplayName("should return job status for existing job")
        void status_ExistingJob_ReturnsStatus() throws Exception {
            JobStatusDto mockStatus = new JobStatusDto(
                    "job-123", 1L, "STARTED",
                    5000, 4500, 10, 50,
                    null,
                    Instant.parse("2026-04-09T10:00:00Z"),
                    null
            );
            when(batchJobService.getStatus("job-123")).thenReturn(mockStatus);

            mockMvc.perform(get("/api/batch/status/job-123"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.jobId").value("job-123"))
                    .andExpect(jsonPath("$.status").value("STARTED"))
                    .andExpect(jsonPath("$.readCount").value(5000))
                    .andExpect(jsonPath("$.writeCount").value(4500))
                    .andExpect(jsonPath("$.skipCount").value(10))
                    .andExpect(jsonPath("$.progressPercent").value(50));
        }

        @Test
        @DisplayName("should return UNKNOWN for non-existing job")
        void status_NonExistingJob_ReturnsUnknown() throws Exception {
            JobStatusDto mockStatus = new JobStatusDto(
                    "unknown-job", null, "UNKNOWN", 0, 0, 0, 0,
                    "No execution found", null, null
            );
            when(batchJobService.getStatus("unknown-job")).thenReturn(mockStatus);

            mockMvc.perform(get("/api/batch/status/unknown-job"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UNKNOWN"))
                    .andExpect(jsonPath("$.errorMessage").isNotEmpty());
        }

        @Test
        @DisplayName("should return completed status with all metrics")
        void status_CompletedJob_ReturnsFullMetrics() throws Exception {
            JobStatusDto mockStatus = new JobStatusDto(
                    "completed-job", 5L, "COMPLETED",
                    100000, 99950, 50, 100,
                    null,
                    Instant.parse("2026-04-09T10:00:00Z"),
                    Instant.parse("2026-04-09T10:30:00Z")
            );
            when(batchJobService.getStatus("completed-job")).thenReturn(mockStatus);

            mockMvc.perform(get("/api/batch/status/completed-job"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("COMPLETED"))
                    .andExpect(jsonPath("$.progressPercent").value(100))
                    .andExpect(jsonPath("$.startTime").isNotEmpty())
                    .andExpect(jsonPath("$.endTime").isNotEmpty());
        }
    }
}

