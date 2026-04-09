package com.example.ryllium.common.config;

import com.example.ryllium.common.dto.ErrorCodes;
import com.example.ryllium.common.dto.ErrorResponse;
import com.example.ryllium.common.exception.ServiceCommunicationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;

/**
 * Custom Feign ErrorDecoder that parses downstream ErrorResponse and wraps it
 * into a ServiceCommunicationException for proper error propagation.
 *
 * <p>This enables the api-gateway to forward detailed error information
 * from batch-processor or data-persister to the frontend.
 */
@Slf4j
public class FeignErrorDecoder implements ErrorDecoder {

    private final ObjectMapper objectMapper;
    private final ErrorDecoder defaultDecoder = new Default();

    public FeignErrorDecoder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Exception decode(String methodKey, Response response) {
        String serviceName = extractServiceName(methodKey);
        int status = response.status();

        try {
            if (response.body() != null) {
                try (InputStream is = response.body().asInputStream()) {
                    ErrorResponse errorResponse = objectMapper.readValue(is, ErrorResponse.class);
                    log.warn("Feign error from {}: status={} code={} message={}",
                            serviceName, status, errorResponse.errorCode(), errorResponse.message());
                    return new ServiceCommunicationException(
                            serviceName,
                            status,
                            errorResponse.errorCode(),
                            errorResponse.message()
                    );
                }
            }
        } catch (IOException e) {
            log.warn("Failed to parse error response from {}: {}", serviceName, e.getMessage());
        }

        // Fallback: use generic error code based on status
        String errorCode = status >= 500 
                ? ErrorCodes.SERVICE_UNAVAILABLE.name() 
                : ErrorCodes.DOWNSTREAM_ERROR.name();
        String message = String.format("Error from %s: HTTP %d", serviceName, status);
        
        return new ServiceCommunicationException(serviceName, status, errorCode, message);
    }

    private String extractServiceName(String methodKey) {
        // methodKey format: "ClassName#methodName(ArgTypes)"
        if (methodKey != null && methodKey.contains("#")) {
            String className = methodKey.substring(0, methodKey.indexOf('#'));
            if (className.contains(".")) {
                className = className.substring(className.lastIndexOf('.') + 1);
            }
            return className.replace("Client", "");
        }
        return "UnknownService";
    }
}

