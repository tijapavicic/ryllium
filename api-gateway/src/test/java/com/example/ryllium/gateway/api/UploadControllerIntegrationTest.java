package com.example.ryllium.gateway.api;

import com.example.ryllium.common.client.BatchProcessorClient;
import com.example.ryllium.common.dto.JobStatusDto;
import com.example.ryllium.gateway.service.UploadForwardingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * Integration tests for API Gateway.
 * Uses @SpringBootTest with a real server to test full HTTP stack.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UploadControllerIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @MockBean
    private UploadForwardingService uploadForwardingService;

    @MockBean
    private BatchProcessorClient batchProcessorClient;

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    @Test
    @DisplayName("Full upload flow: init -> chunk -> finalize -> status")
    void fullUploadFlow() throws Exception {
        // Step 1: Initialize upload
        String initRequest = """
            {
                "filename": "integration-test.csv",
                "totalBytes": 1000,
                "contentType": "text/csv"
            }
            """;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> initEntity = new HttpEntity<>(initRequest, headers);

        ResponseEntity<String> initResponse = restTemplate.postForEntity(
                baseUrl() + "/api/upload/init",
                initEntity,
                String.class
        );

        assertThat(initResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(initResponse.getBody()).contains("uploadId");
        
        // Extract uploadId from response
        String uploadId = extractJsonField(initResponse.getBody(), "uploadId");
        assertThat(uploadId).isNotBlank();

        // Step 2: Upload chunk (mocked forwarding)
        HttpHeaders chunkHeaders = new HttpHeaders();
        chunkHeaders.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        HttpEntity<byte[]> chunkEntity = new HttpEntity<>("test,data,row".getBytes(), chunkHeaders);

        ResponseEntity<Void> chunkResponse = restTemplate.postForEntity(
                baseUrl() + "/api/upload/" + uploadId + "/chunk?chunkIndex=0",
                chunkEntity,
                Void.class
        );

        assertThat(chunkResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);

        // Step 3: Finalize upload
        JobStatusDto mockStatus = new JobStatusDto(
                uploadId, 1L, "STARTING", 0, 0, 0, 0, null, Instant.now(), null
        );
        when(batchProcessorClient.finalizeUpload(eq(uploadId), anyString(), anyLong()))
                .thenReturn(mockStatus);

        ResponseEntity<String> finalizeResponse = restTemplate.postForEntity(
                baseUrl() + "/api/upload/" + uploadId + "/finalize?filename=test.csv&totalBytes=1000",
                null,
                String.class
        );

        assertThat(finalizeResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(finalizeResponse.getBody()).contains("\"status\":\"STARTING\"");

        // Step 4: Get status
        JobStatusDto completedStatus = new JobStatusDto(
                uploadId, 1L, "COMPLETED", 100, 100, 0, 100, null, 
                Instant.now().minusSeconds(60), Instant.now()
        );
        when(batchProcessorClient.getJobStatus(uploadId)).thenReturn(completedStatus);

        ResponseEntity<String> statusResponse = restTemplate.getForEntity(
                baseUrl() + "/api/jobs/" + uploadId + "/status",
                String.class
        );

        assertThat(statusResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(statusResponse.getBody()).contains("\"status\":\"COMPLETED\"");
    }

    @Test
    @DisplayName("Init endpoint returns proper content type")
    void initEndpoint_ReturnsJsonContentType() {
        String initRequest = """
            {
                "filename": "test.csv",
                "totalBytes": 500,
                "contentType": "text/csv"
            }
            """;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>(initRequest, headers);

        ResponseEntity<String> response = restTemplate.postForEntity(
                baseUrl() + "/api/upload/init",
                entity,
                String.class
        );

        assertThat(response.getHeaders().getContentType())
                .isNotNull();
        assertThat(response.getHeaders().getContentType().includes(MediaType.APPLICATION_JSON))
                .isTrue();
    }

    @Test
    @DisplayName("Invalid request returns proper error response")
    void invalidRequest_Returns400WithError() {
        String invalidRequest = """
            {
                "filename": "",
                "totalBytes": -1,
                "contentType": ""
            }
            """;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>(invalidRequest, headers);

        ResponseEntity<String> response = restTemplate.postForEntity(
                baseUrl() + "/api/upload/init",
                entity,
                String.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private String extractJsonField(String json, String field) {
        // Simple extraction for testing - production code should use Jackson
        int start = json.indexOf("\"" + field + "\":\"") + field.length() + 4;
        int end = json.indexOf("\"", start);
        return json.substring(start, end);
    }
}

