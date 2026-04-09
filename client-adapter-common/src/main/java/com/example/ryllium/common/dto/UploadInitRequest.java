package com.example.ryllium.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/**
 * Metadata sent by the browser when initiating a chunked upload session.
 */
public record UploadInitRequest(
        @NotBlank String filename,
        @Positive long totalBytes,
        @NotBlank String contentType
) {}

