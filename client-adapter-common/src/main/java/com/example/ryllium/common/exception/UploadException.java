package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;

/**
 * Exception thrown for upload-related errors.
 * Covers chunk upload issues, finalization problems, and storage errors.
 */
public class UploadException extends RylliumException {

    private final String uploadId;

    public UploadException(String message) {
        super(ErrorCodes.CHUNK_FORWARD_FAILED, message);
        this.uploadId = null;
    }

    public UploadException(String uploadId, String message) {
        super(ErrorCodes.CHUNK_FORWARD_FAILED, message);
        this.uploadId = uploadId;
    }

    public UploadException(ErrorCodes errorCode, String message) {
        super(errorCode, message);
        this.uploadId = null;
    }

    public UploadException(ErrorCodes errorCode, String uploadId, String message) {
        super(errorCode, message);
        this.uploadId = uploadId;
    }

    public UploadException(ErrorCodes errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
        this.uploadId = null;
    }

    public String getUploadId() {
        return uploadId;
    }

    /**
     * Factory method for upload not found.
     */
    public static UploadException notFound(String uploadId) {
        return new UploadException(ErrorCodes.UPLOAD_NOT_FOUND, uploadId,
                String.format("Upload session '%s' not found", uploadId));
    }

    /**
     * Factory method for file too large.
     */
    public static UploadException fileTooLarge(long actualSize, long maxSize) {
        return new UploadException(ErrorCodes.FILE_TOO_LARGE,
                String.format("File size %d bytes exceeds maximum allowed %d bytes", actualSize, maxSize));
    }

    /**
     * Factory method for invalid chunk index.
     */
    public static UploadException invalidChunkIndex(String uploadId, int expected, int actual) {
        return new UploadException(ErrorCodes.INVALID_CHUNK_INDEX, uploadId,
                String.format("Expected chunk %d but received %d", expected, actual));
    }

    /**
     * Factory method for already finalized.
     */
    public static UploadException alreadyFinalized(String uploadId) {
        return new UploadException(ErrorCodes.UPLOAD_ALREADY_FINALIZED, uploadId,
                String.format("Upload '%s' has already been finalized", uploadId));
    }

    /**
     * Factory method for chunk forward failure.
     */
    public static UploadException chunkForwardFailed(String uploadId, Throwable cause) {
        return new UploadException(ErrorCodes.CHUNK_FORWARD_FAILED,
                String.format("Failed to forward chunk for upload '%s': %s", uploadId, cause.getMessage()),
                cause);
    }
}
