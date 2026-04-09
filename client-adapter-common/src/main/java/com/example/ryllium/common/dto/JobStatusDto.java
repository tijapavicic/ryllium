package com.example.ryllium.common.dto;

import java.time.Instant;

/**
 * Snapshot of a Spring Batch JobExecution.
 * Sent from batch-processor → polled by api-gateway → pushed via SSE to browser.
 */
public record JobStatusDto(
        String jobId,           // upload/session UUID (maps to batch job parameter)
        Long   batchExecutionId,
        String status,          // STARTING | STARTED | COMPLETED | FAILED | STOPPED
        long   readCount,
        long   writeCount,
        long   skipCount,
        int    progressPercent,  // 0-100
        String errorMessage,
        Instant startTime,
        Instant endTime
) {}

