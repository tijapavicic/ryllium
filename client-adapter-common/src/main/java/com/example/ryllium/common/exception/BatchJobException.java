package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;

/**
 * Exception thrown when batch job operations fail.
 * Covers job start failures, execution errors, and restart issues.
 */
public class BatchJobException extends RylliumException {

    private final String jobId;

    public BatchJobException(String message) {
        super(ErrorCodes.JOB_START_FAILED, message);
        this.jobId = null;
    }

    public BatchJobException(String jobId, String message) {
        super(ErrorCodes.JOB_START_FAILED, message);
        this.jobId = jobId;
    }

    public BatchJobException(ErrorCodes errorCode, String message) {
        super(errorCode, message);
        this.jobId = null;
    }

    public BatchJobException(ErrorCodes errorCode, String jobId, String message) {
        super(errorCode, message);
        this.jobId = jobId;
    }

    public BatchJobException(String message, Throwable cause) {
        super(ErrorCodes.JOB_START_FAILED, message, cause);
        this.jobId = null;
    }

    public BatchJobException(String jobId, String message, Throwable cause) {
        super(ErrorCodes.JOB_START_FAILED, message, cause);
        this.jobId = jobId;
    }

    public String getJobId() {
        return jobId;
    }

    /**
     * Factory method for job not found.
     */
    public static BatchJobException notFound(String jobId) {
        return new BatchJobException(ErrorCodes.JOB_NOT_FOUND, jobId,
                String.format("Batch job '%s' not found", jobId));
    }

    /**
     * Factory method for job already running.
     */
    public static BatchJobException alreadyRunning(String jobId) {
        return new BatchJobException(ErrorCodes.JOB_ALREADY_RUNNING, jobId,
                String.format("Batch job '%s' is already running", jobId));
    }

    /**
     * Factory method for job start failure.
     */
    public static BatchJobException startFailed(String jobId, Throwable cause) {
        return new BatchJobException(jobId,
                String.format("Failed to start batch job '%s': %s", jobId, cause.getMessage()),
                cause);
    }

    /**
     * Factory method for CSV parse error.
     */
    public static BatchJobException csvParseError(String jobId, int lineNumber, String reason) {
        return new BatchJobException(ErrorCodes.CSV_PARSE_ERROR, jobId,
                String.format("CSV parse error at line %d: %s", lineNumber, reason));
    }
}
