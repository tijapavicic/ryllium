package com.example.ryllium.common.client;

import com.example.ryllium.common.dto.JobStatusDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Feign client used by api-gateway to talk to the batch-processor service.
 *
 * <p>The URL is resolved from {@code ryllium.batch-processor.url} in each
 * consuming service's {@code application.yml}.
 */
@FeignClient(name = "batch-processor", url = "${ryllium.batch-processor.url}")
public interface BatchProcessorClient {

    /**
     * Notify batch-processor that all chunks for {@code uploadId} have arrived
     * and it should launch the Spring Batch job.
     *
     * @return the jobId (same as uploadId) assigned to this run
     */
    @PostMapping("/api/batch/finalize/{uploadId}")
    JobStatusDto finalizeUpload(@PathVariable("uploadId") String uploadId,
                                @RequestParam("filename") String filename,
                                @RequestParam("totalBytes") long totalBytes);

    /** Poll for current job status. */
    @GetMapping("/api/batch/status/{jobId}")
    JobStatusDto getJobStatus(@PathVariable("jobId") String jobId);
}

