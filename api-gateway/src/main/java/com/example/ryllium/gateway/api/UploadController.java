package com.example.ryllium.gateway.api;

import com.example.ryllium.common.client.BatchProcessorClient;
import com.example.ryllium.common.dto.JobStatusDto;
import com.example.ryllium.common.dto.UploadInitRequest;
import com.example.ryllium.common.dto.UploadInitResponse;
import com.example.ryllium.gateway.service.UploadForwardingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Public upload/job API exposed to the web frontend.
 */
@Validated
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UploadController {

    private static final int DEFAULT_CHUNK_SIZE = 64 * 1024 * 1024;
    private static final long SSE_TIMEOUT_MS = Duration.ofMinutes(30).toMillis();

    private final UploadForwardingService uploadForwardingService;
    private final BatchProcessorClient batchProcessorClient;

    @PostMapping("/upload/init")
    public ResponseEntity<UploadInitResponse> initUpload(@Valid @RequestBody UploadInitRequest request) {
        String uploadId = UUID.randomUUID().toString();
        int recommendedChunkSize = request.totalBytes() >= (1L << 30)
                ? DEFAULT_CHUNK_SIZE
                : 8 * 1024 * 1024;
        return ResponseEntity.ok(new UploadInitResponse(uploadId, recommendedChunkSize));
    }

    @PostMapping(path = "/upload/{uploadId}/chunk", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<Void> uploadChunk(@PathVariable String uploadId,
                                            @RequestParam("chunkIndex") @Min(0) int chunkIndex,
                                            HttpServletRequest request) throws Exception {

        uploadForwardingService.forwardChunk(uploadId, chunkIndex, request.getInputStream());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/upload/{uploadId}/finalize")
    public ResponseEntity<JobStatusDto> finalizeUpload(@PathVariable String uploadId,
                                                       @RequestParam("filename") String filename,
                                                       @RequestParam("totalBytes") long totalBytes) {
        JobStatusDto status = batchProcessorClient.finalizeUpload(uploadId, filename, totalBytes);
        return ResponseEntity.accepted().body(status);
    }

    @GetMapping("/jobs/{jobId}/status")
    public ResponseEntity<JobStatusDto> jobStatus(@PathVariable String jobId) {
        return ResponseEntity.ok(batchProcessorClient.getJobStatus(jobId));
    }

    @GetMapping(path = "/jobs/{jobId}/progress", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter jobProgress(@PathVariable String jobId) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

        scheduler.scheduleAtFixedRate(() -> {
            try {
                JobStatusDto status = batchProcessorClient.getJobStatus(jobId);
                emitter.send(SseEmitter.event().name("progress").data(status));

                if ("COMPLETED".equals(status.status()) || "FAILED".equals(status.status())
                        || "STOPPED".equals(status.status())) {
                    emitter.complete();
                }
            } catch (Exception ex) {
                emitter.completeWithError(ex);
            }
        }, 0, 2, TimeUnit.SECONDS);

        emitter.onCompletion(scheduler::shutdownNow);
        emitter.onTimeout(() -> {
            scheduler.shutdownNow();
            emitter.complete();
        });

        return emitter;
    }
}

