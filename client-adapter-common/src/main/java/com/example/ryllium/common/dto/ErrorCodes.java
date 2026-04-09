package com.example.ryllium.common.dto;

import org.springframework.http.HttpStatus;

/**
 * Centralized error codes with HTTP status mapping.
 * Each error code is associated with a default HTTP status and category for consistent API responses.
 */
public enum ErrorCodes {

    // =====================================================================
    // UPLOAD / GATEWAY ERRORS (Category: UPLOAD)
    // =====================================================================
    UPLOAD_NOT_FOUND(HttpStatus.NOT_FOUND, Category.UPLOAD, "Upload session not found or expired"),
    FILE_TOO_LARGE(HttpStatus.BAD_REQUEST, Category.UPLOAD, "File exceeds maximum allowed size"),
    INVALID_CHUNK_INDEX(HttpStatus.BAD_REQUEST, Category.UPLOAD, "Chunk index out of order or duplicate"),
    UPLOAD_ALREADY_FINALIZED(HttpStatus.CONFLICT, Category.UPLOAD, "Cannot add chunks after finalization"),
    CHUNK_FORWARD_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, Category.UPLOAD, "Failed to stream chunk to batch processor"),

    // =====================================================================
    // BATCH PROCESSING ERRORS (Category: BATCH)
    // =====================================================================
    JOB_START_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, Category.BATCH, "Spring Batch job could not be started"),
    JOB_NOT_FOUND(HttpStatus.NOT_FOUND, Category.BATCH, "Job with given ID not found"),
    JOB_ALREADY_RUNNING(HttpStatus.CONFLICT, Category.BATCH, "Job is already running; cannot restart"),
    CSV_PARSE_ERROR(HttpStatus.BAD_REQUEST, Category.BATCH, "Error parsing CSV row"),
    UNSUPPORTED_FILE_FORMAT(HttpStatus.BAD_REQUEST, Category.BATCH, "Unsupported file format"),

    // =====================================================================
    // PERSISTENCE ERRORS (Category: PERSISTENCE)
    // =====================================================================
    PERSISTENCE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, Category.PERSISTENCE, "Database operation failed"),
    DUPLICATE_RECORD(HttpStatus.CONFLICT, Category.PERSISTENCE, "Duplicate record detected"),
    DATA_VALIDATION_FAILED(HttpStatus.BAD_REQUEST, Category.PERSISTENCE, "Data validation failed before persistence"),

    // =====================================================================
    // SERVICE COMMUNICATION ERRORS (Category: SERVICE)
    // =====================================================================
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, Category.SERVICE, "Downstream service unavailable"),
    SERVICE_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, Category.SERVICE, "Timeout while communicating with downstream service"),
    DOWNSTREAM_ERROR(HttpStatus.BAD_GATEWAY, Category.SERVICE, "Downstream service returned unexpected error"),

    // =====================================================================
    // VALIDATION ERRORS (Category: VALIDATION)
    // =====================================================================
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, Category.VALIDATION, "Request validation failed"),
    MISSING_PARAMETER(HttpStatus.BAD_REQUEST, Category.VALIDATION, "Required parameter is missing"),
    INVALID_PARAMETER(HttpStatus.BAD_REQUEST, Category.VALIDATION, "Invalid parameter value"),

    // =====================================================================
    // GENERAL ERRORS (Category: INTERNAL)
    // =====================================================================
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, Category.INTERNAL, "Unexpected internal server error");

    private final HttpStatus httpStatus;
    private final Category category;
    private final String defaultMessage;

    ErrorCodes(HttpStatus httpStatus, Category category, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.category = category;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public int getStatusCode() {
        return httpStatus.value();
    }

    public Category getCategory() {
        return category;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }

    /**
     * Error categories for grouping and filtering.
     */
    public enum Category {
        UPLOAD,
        BATCH,
        PERSISTENCE,
        SERVICE,
        VALIDATION,
        INTERNAL
    }
}

