package com.example.ryllium.common.dto;

/**
 * Result of a single bulk-insert call to data-persister.
 */
public record PersistBatchResponse(
        int persisted,
        int failed
) {}

