package com.example.ryllium.common.dto;

import java.util.Map;

/**
 * One parsed record from the uploaded CSV/TSV payload.
 * {@code fields} is a column-name → value map produced by the batch ItemProcessor.
 */
public record DataRecordDto(
        String jobId,
        int    lineNumber,
        Map<String, String> fields
) {}

