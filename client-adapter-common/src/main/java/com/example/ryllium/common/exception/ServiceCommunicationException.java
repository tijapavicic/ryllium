package com.example.ryllium.common.exception;

import com.example.ryllium.common.dto.ErrorCodes;

/**
 * Exception thrown when communication with a downstream service fails.
 * Preserves the original error information from the downstream service.
 */
public class ServiceCommunicationException extends RylliumException {

    private final String downstreamService;
    private final int downstreamStatus;
    private final String downstreamErrorCode;

    public ServiceCommunicationException(String downstreamService, String message) {
        super(ErrorCodes.SERVICE_UNAVAILABLE, message);
        this.downstreamService = downstreamService;
        this.downstreamStatus = 0;
        this.downstreamErrorCode = null;
    }

    public ServiceCommunicationException(String downstreamService, String message, Throwable cause) {
        super(ErrorCodes.SERVICE_UNAVAILABLE, message, cause);
        this.downstreamService = downstreamService;
        this.downstreamStatus = 0;
        this.downstreamErrorCode = null;
    }

    public ServiceCommunicationException(String downstreamService, int downstreamStatus,
                                          String downstreamErrorCode, String message) {
        super(mapStatusToErrorCode(downstreamStatus), message);
        this.downstreamService = downstreamService;
        this.downstreamStatus = downstreamStatus;
        this.downstreamErrorCode = downstreamErrorCode;
    }

    /**
     * Factory method for connection timeout.
     */
    public static ServiceCommunicationException timeout(String serviceName) {
        return new ServiceCommunicationException(
                serviceName,
                String.format("Timeout connecting to %s service", serviceName)
        ) {
            @Override
            public ErrorCodes getErrorCode() {
                return ErrorCodes.SERVICE_TIMEOUT;
            }
            
            @Override
            public String getErrorCodeName() {
                return ErrorCodes.SERVICE_TIMEOUT.name();
            }
            
            @Override
            public int getHttpStatus() {
                return ErrorCodes.SERVICE_TIMEOUT.getStatusCode();
            }
        };
    }

    /**
     * Factory method for connection refused.
     */
    public static ServiceCommunicationException unavailable(String serviceName) {
        return new ServiceCommunicationException(
                serviceName,
                String.format("%s service is unavailable", serviceName)
        );
    }

    private static ErrorCodes mapStatusToErrorCode(int status) {
        if (status >= 500) {
            return ErrorCodes.SERVICE_UNAVAILABLE;
        } else if (status >= 400) {
            return ErrorCodes.DOWNSTREAM_ERROR;
        }
        return ErrorCodes.SERVICE_UNAVAILABLE;
    }

    public String getDownstreamService() {
        return downstreamService;
    }

    public int getDownstreamStatus() {
        return downstreamStatus;
    }

    public String getDownstreamErrorCode() {
        return downstreamErrorCode;
    }

    @Override
    public int getHttpStatus() {
        // Map downstream 4xx to 400, downstream 5xx to 502
        if (downstreamStatus >= 400 && downstreamStatus < 500) {
            return 400;
        }
        return 502;
    }
}
