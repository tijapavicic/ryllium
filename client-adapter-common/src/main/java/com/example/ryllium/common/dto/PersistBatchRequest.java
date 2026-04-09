package com.example.ryllium.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Payload sent by batch-processor → data-persister for bulk MongoDB insert.
 * One call per Spring Batch chunk (default 500 records).
 */
public record PersistBatchRequest(
        @NotBlank String jobId,
        @NotEmpty List<DataRecordDto> records
) {}

