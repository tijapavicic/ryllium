package com.example.ryllium.persister.api;

import com.example.ryllium.common.dto.DataRecordDto;
import com.example.ryllium.common.dto.PersistBatchRequest;
import com.example.ryllium.persister.model.DataRecord;
import com.example.ryllium.persister.repository.DataRecordRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for Data Persister with real MongoDB via Testcontainers.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Testcontainers
class PersistControllerIntegrationTest {

    @Container
    static MongoDBContainer mongoDBContainer = new MongoDBContainer("mongo:7.0")
            .withExposedPorts(27017);

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongoDBContainer::getReplicaSetUrl);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DataRecordRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("should persist batch and store in MongoDB")
    void persistBatch_ValidRequest_StoresInMongo() throws Exception {
        PersistBatchRequest request = new PersistBatchRequest(
                "integration-job-1",
                List.of(
                        new DataRecordDto("integration-job-1", 1, Map.of("name", "Alice", "amount", "100")),
                        new DataRecordDto("integration-job-1", 2, Map.of("name", "Bob", "amount", "200")),
                        new DataRecordDto("integration-job-1", 3, Map.of("name", "Charlie", "amount", "300"))
                )
        );

        mockMvc.perform(post("/api/persist/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persisted").value(3))
                .andExpect(jsonPath("$.failed").value(0));

        // Verify data was stored in MongoDB
        long count = repository.countByJobId("integration-job-1");
        assertThat(count).isEqualTo(3);

        List<DataRecord> records = repository.findAll();
        assertThat(records).hasSize(3);
        assertThat(records).allMatch(r -> r.getJobId().equals("integration-job-1"));
    }

    @Test
    @DisplayName("should delete job data from MongoDB")
    void deleteJobData_ExistingJob_RemovesFromMongo() throws Exception {
        // First, persist some data
        PersistBatchRequest request = new PersistBatchRequest(
                "job-to-delete",
                List.of(
                        new DataRecordDto("job-to-delete", 1, Map.of("col1", "val1")),
                        new DataRecordDto("job-to-delete", 2, Map.of("col1", "val2"))
                )
        );

        mockMvc.perform(post("/api/persist/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        assertThat(repository.countByJobId("job-to-delete")).isEqualTo(2);

        // Now delete
        mockMvc.perform(delete("/api/persist/job/job-to-delete"))
                .andExpect(status().isNoContent());

        // Verify deletion
        assertThat(repository.countByJobId("job-to-delete")).isEqualTo(0);
    }

    @Test
    @DisplayName("should isolate data between different jobs")
    void persistBatch_MultipleJobs_IsolatedData() throws Exception {
        // Persist data for job A
        PersistBatchRequest requestA = new PersistBatchRequest(
                "job-a",
                List.of(new DataRecordDto("job-a", 1, Map.of("source", "A")))
        );
        mockMvc.perform(post("/api/persist/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestA)))
                .andExpect(status().isOk());

        // Persist data for job B
        PersistBatchRequest requestB = new PersistBatchRequest(
                "job-b",
                List.of(
                        new DataRecordDto("job-b", 1, Map.of("source", "B")),
                        new DataRecordDto("job-b", 2, Map.of("source", "B"))
                )
        );
        mockMvc.perform(post("/api/persist/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestB)))
                .andExpect(status().isOk());

        // Verify counts
        assertThat(repository.countByJobId("job-a")).isEqualTo(1);
        assertThat(repository.countByJobId("job-b")).isEqualTo(2);

        // Delete job A
        mockMvc.perform(delete("/api/persist/job/job-a"))
                .andExpect(status().isNoContent());

        // Job B data should remain
        assertThat(repository.countByJobId("job-a")).isEqualTo(0);
        assertThat(repository.countByJobId("job-b")).isEqualTo(2);
    }

    @Test
    @DisplayName("should handle large batch efficiently")
    void persistBatch_LargeBatch_CompletesSuccessfully() throws Exception {
        List<DataRecordDto> records = new java.util.ArrayList<>();
        for (int i = 1; i <= 1000; i++) {
            records.add(new DataRecordDto("large-job", i, Map.of(
                    "id", String.valueOf(i),
                    "name", "User" + i,
                    "email", "user" + i + "@example.com"
            )));
        }
        PersistBatchRequest request = new PersistBatchRequest("large-job", records);

        mockMvc.perform(post("/api/persist/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persisted").value(1000))
                .andExpect(jsonPath("$.failed").value(0));

        assertThat(repository.countByJobId("large-job")).isEqualTo(1000);
    }

    @Test
    @DisplayName("should preserve field data integrity")
    void persistBatch_ComplexFields_PreservesData() throws Exception {
        Map<String, String> complexFields = Map.of(
                "firstName", "John",
                "lastName", "Doe",
                "email", "john.doe@example.com",
                "phone", "+1-555-123-4567",
                "amount", "1234.56",
                "status", "ACTIVE"
        );
        PersistBatchRequest request = new PersistBatchRequest(
                "complex-job",
                List.of(new DataRecordDto("complex-job", 1, complexFields))
        );

        mockMvc.perform(post("/api/persist/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        List<DataRecord> records = repository.findAll();
        assertThat(records).hasSize(1);
        
        DataRecord record = records.get(0);
        assertThat(record.getFields()).containsEntry("firstName", "John");
        assertThat(record.getFields()).containsEntry("email", "john.doe@example.com");
        assertThat(record.getFields()).containsEntry("amount", "1234.56");
    }
}

