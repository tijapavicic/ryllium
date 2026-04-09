package com.example.ryllium.common.dto;

/**
 * Returned to the browser after a session is initiated.
 * The browser uses {@code uploadId} for all subsequent chunk requests.
 */
public record UploadInitResponse(
        String uploadId,
        int recommendedChunkSizeBytes
) {}

