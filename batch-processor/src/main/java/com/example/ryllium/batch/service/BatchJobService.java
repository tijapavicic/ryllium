package com.example.ryllium.batch.service;

import com.example.ryllium.common.dto.JobStatusDto;
import com.example.ryllium.common.exception.BatchJobException;
import com.example.ryllium.common.exception.RylliumException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Launches and tracks upload-processing jobs.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BatchJobService {

    private final JobLauncher jobLauncher;
    private final JobExplorer jobExplorer;
    private final Job uploadProcessingJob;
    private final UploadStorageService uploadStorageService;

    private final Map<String, Long> jobExecutionsByJobId = new ConcurrentHashMap<>();

    public JobStatusDto finalizeAndLaunch(String jobId, String filename, long totalBytes) throws Exception {
        Path uploadFile = uploadStorageService.getUploadFile(jobId);
        if (!Files.exists(uploadFile)) {
            throw BatchJobException.notFound(jobId);
        }

        JobParameters params = new JobParametersBuilder()
                .addString("jobId", jobId)
                .addString("filePath", uploadFile.toAbsolutePath().toString())
                .addString("filename", filename)
                .addLong("totalBytes", totalBytes)
                .addLong("submittedAt", System.currentTimeMillis())
                .toJobParameters();

        JobExecution execution = jobLauncher.run(uploadProcessingJob, params);
        jobExecutionsByJobId.put(jobId, execution.getId());
        log.info("Launched jobId={} executionId={} file={}", jobId, execution.getId(), uploadFile);
        return toStatus(jobId, execution);
    }

    public JobStatusDto getStatus(String jobId) {
        Long executionId = jobExecutionsByJobId.get(jobId);
        if (executionId == null) {
            throw BatchJobException.notFound(jobId);
        }

        JobExecution execution = jobExplorer.getJobExecution(executionId);
        if (execution == null) {
            throw BatchJobException.notFound(jobId);
        }

        return toStatus(jobId, execution);
    }

    private JobStatusDto toStatus(String jobId, JobExecution execution) {
        long readCount = execution.getStepExecutions().stream().mapToLong(StepExecution::getReadCount).sum();
        long writeCount = execution.getStepExecutions().stream().mapToLong(StepExecution::getWriteCount).sum();
        long skipCount = execution.getStepExecutions().stream().mapToLong(StepExecution::getSkipCount).sum();

        String error = extractErrorMessage(execution);
        int progress = progressPercent(execution.getStatus(), readCount);

        return new JobStatusDto(
                jobId,
                execution.getId(),
                execution.getStatus().name(),
                readCount,
                writeCount,
                skipCount,
                progress,
                error,
                toInstant(execution.getStartTime()),
                toInstant(execution.getEndTime())
        );
    }

    /**
     * Extract a meaningful error message from job execution failures.
     * Prioritizes domain exceptions (RylliumException) for clear messages.
     */
    private String extractErrorMessage(JobExecution execution) {
        if (execution.getStatus() != BatchStatus.FAILED) {
            return null;
        }

        List<Throwable> failures = execution.getAllFailureExceptions();
        if (failures.isEmpty()) {
            // Check step failures
            for (StepExecution step : execution.getStepExecutions()) {
                if (step.getStatus() == BatchStatus.FAILED) {
                    String exitDesc = step.getExitStatus().getExitDescription();
                    if (exitDesc != null && !exitDesc.isBlank()) {
                        return formatExitDescription(exitDesc);
                    }
                }
            }
            return "Job failed - check logs for details";
        }

        // Find the most informative exception
        for (Throwable t : failures) {
            // Unwrap to find RylliumException
            Throwable cause = t;
            while (cause != null) {
                if (cause instanceof RylliumException rex) {
                    return String.format("[%s] %s", rex.getErrorCodeName(), rex.getMessage());
                }
                cause = cause.getCause();
            }
        }

        // No RylliumException found, format the first exception
        Throwable first = failures.get(0);
        String rootMessage = getRootCauseMessage(first);
        String exceptionType = getSimpleExceptionType(first);
        
        return String.format("%s: %s", exceptionType, rootMessage);
    }

    /**
     * Format exit description for readability.
     */
    private String formatExitDescription(String exitDesc) {
        // Exit descriptions often contain stack traces, extract the useful part
        String[] lines = exitDesc.split("\n");
        if (lines.length > 0) {
            String firstLine = lines[0].trim();
            // Remove common prefixes
            if (firstLine.startsWith("java.lang.") || firstLine.startsWith("java.io.")) {
                int colonIdx = firstLine.indexOf(": ");
                if (colonIdx > 0) {
                    return firstLine.substring(colonIdx + 2);
                }
            }
            // Truncate if too long
            if (firstLine.length() > 200) {
                return firstLine.substring(0, 200) + "...";
            }
            return firstLine;
        }
        return exitDesc.length() > 200 ? exitDesc.substring(0, 200) + "..." : exitDesc;
    }

    /**
     * Get root cause message from exception chain.
     */
    private String getRootCauseMessage(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String msg = root.getMessage();
        if (msg == null || msg.isBlank()) {
            msg = root.getClass().getSimpleName();
        }
        return msg.length() > 200 ? msg.substring(0, 200) + "..." : msg;
    }

    /**
     * Get simplified exception type name.
     */
    private String getSimpleExceptionType(Throwable t) {
        String name = t.getClass().getSimpleName();
        // Remove "Exception" suffix for brevity
        if (name.endsWith("Exception") && name.length() > 9) {
            name = name.substring(0, name.length() - 9);
        }
        return name;
    }

    private int progressPercent(BatchStatus status, long readCount) {
        return switch (status) {
            case COMPLETED -> 100;
            case FAILED, STOPPED, ABANDONED -> 100; // Terminal states
            case STARTING -> 0;
            case STARTED -> readCount > 0 ? Math.min(99, (int) (readCount / 100)) : 1;
            default -> 0;
        };
    }

    private Instant toInstant(java.time.LocalDateTime dateTime) {
        return Optional.ofNullable(dateTime)
                .map(dt -> dt.atZone(ZoneId.systemDefault()).toInstant())
                .orElse(null);
    }
}

