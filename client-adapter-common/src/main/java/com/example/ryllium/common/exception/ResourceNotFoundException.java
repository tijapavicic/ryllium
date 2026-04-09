package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;

/**
 * Exception thrown when a requested resource is not found.
 * Maps to HTTP 404.
 */
public class ResourceNotFoundException extends RylliumException {

    public ResourceNotFoundException(ErrorCodes errorCode) {
        super(errorCode);
    }

    public ResourceNotFoundException(ErrorCodes errorCode, String message) {
        super(errorCode, message);
    }

    public ResourceNotFoundException(String resourceType, String resourceId) {
        super(ErrorCodes.JOB_NOT_FOUND,
                String.format("%s with ID '%s' not found", resourceType, resourceId));
    }

    /**
     * Factory method for job not found.
     */
    public static ResourceNotFoundException jobNotFound(String jobId) {
        return new ResourceNotFoundException("Job", jobId);
    }

    /**
     * Factory method for upload not found.
     */
    public static ResourceNotFoundException uploadNotFound(String uploadId) {
        return new ResourceNotFoundException(ErrorCodes.UPLOAD_NOT_FOUND,
                String.format("Upload session '%s' not found", uploadId));
    }

    @Override
    public int getHttpStatus() {
        return 404;
    }
}
