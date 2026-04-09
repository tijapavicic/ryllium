package com.example.ryllium.batch.api;

import com.example.ryllium.batch.service.BatchJobService;
import com.example.ryllium.batch.service.UploadStorageService;
import com.example.ryllium.common.dto.JobStatusDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Receives streamed chunks and orchestrates Spring Batch job lifecycle.
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/batch")
@RequiredArgsConstructor
public class BatchController {

    private final UploadStorageService uploadStorageService;
    private final BatchJobService batchJobService;

    @PostMapping("/chunk/{uploadId}")
    public ResponseEntity<Void> uploadChunk(@PathVariable String uploadId,
                                            @RequestParam("chunkIndex") int chunkIndex,
                                            HttpServletRequest request) throws Exception {

        uploadStorageService.appendChunk(uploadId, request.getInputStream());
        log.debug("chunk accepted uploadId={} chunkIndex={} contentLength={}",
                uploadId, chunkIndex, request.getContentLengthLong());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/finalize/{uploadId}")
    public ResponseEntity<JobStatusDto> finalizeUpload(
            @PathVariable String uploadId,
            @RequestParam("filename") @NotBlank String filename,
            @RequestParam("totalBytes") @PositiveOrZero long totalBytes) throws Exception {

        JobStatusDto status = batchJobService.finalizeAndLaunch(uploadId, filename, totalBytes);
        return ResponseEntity.accepted().body(status);
    }

    @GetMapping("/status/{jobId}")
    public ResponseEntity<JobStatusDto> status(@PathVariable String jobId) {
        return ResponseEntity.ok(batchJobService.getStatus(jobId));
    }
}

