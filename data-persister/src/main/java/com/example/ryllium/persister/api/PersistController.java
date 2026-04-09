package com.example.ryllium.persister.api;

import com.example.ryllium.common.dto.PersistBatchRequest;
import com.example.ryllium.common.dto.PersistBatchResponse;
import com.example.ryllium.persister.service.PersistenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST endpoints consumed by the batch-processor via Feign.
 */
@Slf4j
@RestController
@RequestMapping("/api/persist")
@RequiredArgsConstructor
public class PersistController {

    private final PersistenceService persistenceService;

    /**
     * Bulk-insert a chunk of records.
     * The batch-processor calls this once per Spring Batch commit interval.
     */
    @PostMapping("/batch")
    public ResponseEntity<PersistBatchResponse> persistBatch(
            @Valid @RequestBody PersistBatchRequest request) {

        log.debug("persistBatch: job={} size={}", request.jobId(), request.records().size());
        PersistBatchResponse resp = persistenceService.bulkPersist(request);
        return ResponseEntity.ok(resp);
    }

    /**
     * Delete all records for a job.
     * Called by the batch-processor on job failure to avoid partial data.
     */
    @DeleteMapping("/job/{jobId}")
    public ResponseEntity<Void> deleteJobData(@PathVariable String jobId) {
        log.info("deleteJobData: job={}", jobId);
        persistenceService.deleteByJobId(jobId);
        return ResponseEntity.noContent().build();
    }
}

