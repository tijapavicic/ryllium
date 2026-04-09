package com.example.ryllium.common.client;

import com.example.ryllium.common.dto.PersistBatchRequest;
import com.example.ryllium.common.dto.PersistBatchResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Feign client used by batch-processor to write records into data-persister.
 *
 * <p>URL resolved from {@code ryllium.data-persister.url}.
 */
@FeignClient(name = "data-persister", url = "${ryllium.data-persister.url}")
public interface DataPersisterClient {

    /**
     * Bulk-insert a chunk of processed records into MongoDB.
     * Called once per Spring Batch commit interval (500 records by default).
     */
    @PostMapping("/api/persist/batch")
    PersistBatchResponse persistBatch(@RequestBody PersistBatchRequest request);

    /** Remove all persisted records for a job (used on job failure / cleanup). */
    @DeleteMapping("/api/persist/job/{jobId}")
    void deleteJobData(@PathVariable("jobId") String jobId);
}

