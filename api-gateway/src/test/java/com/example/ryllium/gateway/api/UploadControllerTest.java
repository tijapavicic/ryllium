package com.example.ryllium.gateway.api;

import com.example.ryllium.common.client.BatchProcessorClient;
import com.example.ryllium.common.dto.JobStatusDto;
import com.example.ryllium.gateway.service.UploadForwardingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit tests for {@link UploadController}.
 * Uses @WebMvcTest to test the controller layer in isolation.
 */
@WebMvcTest(UploadController.class)
class UploadControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UploadForwardingService uploadForwardingService;

    @MockBean
    private BatchProcessorClient batchProcessorClient;

    @Nested
    @DisplayName("POST /api/upload/init")
    class InitUploadTests {

        @Test
        @DisplayName("should return uploadId and recommended chunk size for valid request")
        void initUpload_ValidRequest_ReturnsUploadId() throws Exception {
            String requestBody = """
                {
                    "filename": "test-file.csv",
                    "totalBytes": 1000000,
                    "contentType": "text/csv"
                }
                """;

            mockMvc.perform(post("/api/upload/init")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.uploadId").isNotEmpty())
                    .andExpect(jsonPath("$.uploadId").isString())
                    .andExpect(jsonPath("$.recommendedChunkSizeBytes").isNumber())
                    .andExpect(jsonPath("$.recommendedChunkSizeBytes").value(greaterThan(0)));
        }

        @Test
        @DisplayName("should return 64MB chunk size for files >= 1GB")
        void initUpload_LargeFile_Returns64MbChunkSize() throws Exception {
            String requestBody = """
                {
                    "filename": "huge-file.csv",
                    "totalBytes": 1073741824,
                    "contentType": "text/csv"
                }
                """;

            mockMvc.perform(post("/api/upload/init")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.recommendedChunkSizeBytes").value(67108864)); // 64MB
        }

        @Test
        @DisplayName("should return 8MB chunk size for files < 1GB")
        void initUpload_SmallFile_Returns8MbChunkSize() throws Exception {
            String requestBody = """
                {
                    "filename": "small-file.csv",
                    "totalBytes": 500000000,
                    "contentType": "text/csv"
                }
                """;

            mockMvc.perform(post("/api/upload/init")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.recommendedChunkSizeBytes").value(8388608)); // 8MB
        }

        @Test
        @DisplayName("should return 400 for missing filename")
        void initUpload_MissingFilename_Returns400() throws Exception {
            String requestBody = """
                {
                    "totalBytes": 1000000,
                    "contentType": "text/csv"
                }
                """;

            mockMvc.perform(post("/api/upload/init")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 400 for non-positive totalBytes")
        void initUpload_InvalidTotalBytes_Returns400() throws Exception {
            String requestBody = """
                {
                    "filename": "test.csv",
                    "totalBytes": 0,
                    "contentType": "text/csv"
                }
                """;

            mockMvc.perform(post("/api/upload/init")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("POST /api/upload/{uploadId}/chunk")
    class UploadChunkTests {

        @Test
        @DisplayName("should forward chunk to batch processor and return 202")
        void uploadChunk_ValidChunk_Returns202() throws Exception {
            doNothing().when(uploadForwardingService)
                    .forwardChunk(anyString(), anyInt(), any());

            byte[] chunkData = "id,name,value\n1,test,100".getBytes();

            mockMvc.perform(post("/api/upload/test-upload-id/chunk")
                            .param("chunkIndex", "0")
                            .contentType(MediaType.APPLICATION_OCTET_STREAM)
                            .content(chunkData))
                    .andExpect(status().isAccepted());

            verify(uploadForwardingService).forwardChunk(eq("test-upload-id"), eq(0), any());
        }

        @Test
        @DisplayName("should forward multiple chunks for same upload")
        void uploadChunk_MultipleChunks_AllAccepted() throws Exception {
            doNothing().when(uploadForwardingService)
                    .forwardChunk(anyString(), anyInt(), any());

            for (int i = 0; i < 3; i++) {
                mockMvc.perform(post("/api/upload/test-upload/chunk")
                                .param("chunkIndex", String.valueOf(i))
                                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                                .content(("chunk-" + i).getBytes()))
                        .andExpect(status().isAccepted());
            }

            verify(uploadForwardingService, times(3)).forwardChunk(eq("test-upload"), anyInt(), any());
        }
    }

    @Nested
    @DisplayName("POST /api/upload/{uploadId}/finalize")
    class FinalizeUploadTests {

        @Test
        @DisplayName("should finalize upload and return job status")
        void finalizeUpload_ValidRequest_ReturnsJobStatus() throws Exception {
            JobStatusDto mockStatus = new JobStatusDto(
                    "test-upload-id",
                    1L,
                    "STARTING",
                    0, 0, 0, 0,
                    null,
                    Instant.now(),
                    null
            );
            when(batchProcessorClient.finalizeUpload(anyString(), anyString(), anyLong()))
                    .thenReturn(mockStatus);

            mockMvc.perform(post("/api/upload/test-upload-id/finalize")
                            .param("filename", "test.csv")
                            .param("totalBytes", "12345"))
                    .andExpect(status().isAccepted())
                    .andExpect(jsonPath("$.jobId").value("test-upload-id"))
                    .andExpect(jsonPath("$.status").value("STARTING"));

            verify(batchProcessorClient).finalizeUpload("test-upload-id", "test.csv", 12345L);
        }
    }

    @Nested
    @DisplayName("GET /api/jobs/{jobId}/status")
    class JobStatusTests {

        @Test
        @DisplayName("should return current job status")
        void jobStatus_ExistingJob_ReturnsStatus() throws Exception {
            JobStatusDto mockStatus = new JobStatusDto(
                    "job-123",
                    1L,
                    "STARTED",
                    500, 450, 5, 50,
                    null,
                    Instant.parse("2026-04-09T10:00:00Z"),
                    null
            );
            when(batchProcessorClient.getJobStatus("job-123")).thenReturn(mockStatus);

            mockMvc.perform(get("/api/jobs/job-123/status"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.jobId").value("job-123"))
                    .andExpect(jsonPath("$.status").value("STARTED"))
                    .andExpect(jsonPath("$.readCount").value(500))
                    .andExpect(jsonPath("$.writeCount").value(450))
                    .andExpect(jsonPath("$.progressPercent").value(50));
        }

        @Test
        @DisplayName("should return completed job status")
        void jobStatus_CompletedJob_ReturnsCompletedStatus() throws Exception {
            JobStatusDto mockStatus = new JobStatusDto(
                    "job-456",
                    2L,
                    "COMPLETED",
                    10000, 10000, 0, 100,
                    null,
                    Instant.parse("2026-04-09T10:00:00Z"),
                    Instant.parse("2026-04-09T10:05:00Z")
            );
            when(batchProcessorClient.getJobStatus("job-456")).thenReturn(mockStatus);

            mockMvc.perform(get("/api/jobs/job-456/status"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("COMPLETED"))
                    .andExpect(jsonPath("$.progressPercent").value(100))
                    .andExpect(jsonPath("$.endTime").isNotEmpty());
        }
    }
}

