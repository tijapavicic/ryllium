package com.example.ryllium.batch.job;

import com.example.ryllium.common.client.DataPersisterClient;
import com.example.ryllium.common.dto.DataRecordDto;
import com.example.ryllium.common.dto.PersistBatchRequest;
import com.example.ryllium.common.dto.PersistBatchResponse;
import com.example.ryllium.common.exception.BatchJobException;
import com.example.ryllium.common.exception.ServiceCommunicationException;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.ConnectException;
import java.util.ArrayList;

/**
 * Writes each batch chunk to data-persister via Feign.
 *
 * <p>Handles communication errors by wrapping them in domain exceptions
 * with clear error messages for job status reporting.
 */
@Slf4j
@Component
@StepScope
@RequiredArgsConstructor
public class RecordPersistingWriter implements ItemWriter<DataRecordDto> {

    private final DataPersisterClient dataPersisterClient;

    @Value("#{jobParameters['jobId']}")
    private String jobId;

    @Override
    public void write(Chunk<? extends DataRecordDto> chunk) throws Exception {
        log.info("Writing {} records for jobId={}", chunk.size(), jobId);

        PersistBatchRequest request = new PersistBatchRequest(jobId, new ArrayList<>(chunk.getItems()));

        try {
            PersistBatchResponse response = dataPersisterClient.persistBatch(request);

            log.info("Persisted: persisted={} failed={} for jobId={}",
                    response.persisted(), response.failed(), jobId);

            // Check if any records failed to persist
            if (response.failed() > 0) {
                String errorMsg = String.format(
                        "Partial write failure: %d of %d records failed to persist",
                        response.failed(), chunk.size());
                log.warn("jobId={}: {}", jobId, errorMsg);

                // If all failed, throw exception
                if (response.persisted() == 0) {
                    throw BatchJobException.startFailed(jobId,
                            new RuntimeException("All records in chunk failed to persist"));
                }
            }

        } catch (FeignException.ServiceUnavailable e) {
            log.error("jobId={}: Data persister service unavailable", jobId, e);
            throw ServiceCommunicationException.unavailable("data-persister");

        } catch (FeignException.GatewayTimeout e) {
            log.error("jobId={}: Timeout communicating with data persister: {}", jobId, e.getMessage());
            throw ServiceCommunicationException.timeout("data-persister");

        } catch (FeignException e) {
            log.error("jobId={}: Feign error status={} communicating with data persister",
                    jobId, e.status(), e);
            String errorBody = extractErrorMessage(e);
            throw new ServiceCommunicationException(
                    "data-persister",
                    e.status(),
                    extractErrorCode(e),
                    String.format("Data persister error (HTTP %d): %s", e.status(), errorBody)
            );

        } catch (Exception e) {
            if (isConnectionError(e)) {
                log.error("jobId={}: Connection refused to data persister", jobId, e);
                throw ServiceCommunicationException.unavailable("data-persister");
            }
            // Re-throw domain exceptions as-is
            if (e instanceof BatchJobException || e instanceof ServiceCommunicationException) {
                throw e;
            }
            // Wrap unexpected errors
            log.error("jobId={}: Unexpected error during persistence", jobId, e);
            throw BatchJobException.startFailed(jobId, e);
        }
    }

    private boolean isConnectionError(Exception e) {
        Throwable cause = e;
        while (cause != null) {
            if (cause instanceof ConnectException ||
                    cause.getClass().getSimpleName().contains("ConnectException")) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    private String extractErrorMessage(FeignException e) {
        String content = e.contentUTF8();
        if (content == null || content.isBlank()) {
            return e.getMessage();
        }
        // Try to extract message from JSON response
        if (content.contains("\"message\"")) {
            int start = content.indexOf("\"message\"");
            int valueStart = content.indexOf(":", start) + 1;
            int valueEnd = content.indexOf(",", valueStart);
            if (valueEnd < 0) valueEnd = content.indexOf("}", valueStart);
            if (valueEnd > valueStart) {
                String msg = content.substring(valueStart, valueEnd).trim();
                // Remove quotes
                if (msg.startsWith("\"")) msg = msg.substring(1);
                if (msg.endsWith("\"")) msg = msg.substring(0, msg.length() - 1);
                return msg;
            }
        }
        // Truncate if too long
        return content.length() > 200 ? content.substring(0, 200) + "..." : content;
    }

    private String extractErrorCode(FeignException e) {
        String content = e.contentUTF8();
        if (content != null && content.contains("\"errorCode\"")) {
            int start = content.indexOf("\"errorCode\"");
            int valueStart = content.indexOf(":", start) + 1;
            int valueEnd = content.indexOf(",", valueStart);
            if (valueEnd < 0) valueEnd = content.indexOf("}", valueStart);
            if (valueEnd > valueStart) {
                String code = content.substring(valueStart, valueEnd).trim();
                if (code.startsWith("\"")) code = code.substring(1);
                if (code.endsWith("\"")) code = code.substring(0, code.length() - 1);
                return code;
            }
        }
        return null;
    }
}
