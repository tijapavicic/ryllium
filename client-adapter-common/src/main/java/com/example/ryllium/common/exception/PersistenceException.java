package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;

/**
 * Exception thrown when persistence operations fail.
 for * Maps to HTTP 500.
 */
public class PersistenceException extends RylliumException {

    public PersistenceException(String message) {
        super(ErrorCodes.PERSISTENCE_FAILED, message);
    }

    public PersistenceException(String message, Throwable cause) {
        super(ErrorCodes.PERSISTENCE_FAILED, message, cause);
    }

    public PersistenceException(ErrorCodes errorCode, String message) {
        super(errorCode, message);
    }

    public PersistenceException(ErrorCodes errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }

    /**
     * Factory method for duplicate key error.
     */
    public static PersistenceException duplicateKey(String key) {
        return new PersistenceException(
                ErrorCodes.DUPLICATE_RECORD,
                String.format("Record with key '%s' already exists", key)
        );
    }

    /**
     * Factory method for connection error.
     */
    public static PersistenceException connectionFailed(String database, Throwable cause) {
        return new PersistenceException(
                String.format("Failed to connect to %s database", database),
                cause
        );
    }
}
