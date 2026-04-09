package com.example.ryllium.batch.service;

import com.example.ryllium.common.dto.JobStatusDto;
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
            return new JobStatusDto(jobId, null, "NOT_FOUND", 0, 0, 0, 0,
                    "No uploaded file found for jobId=" + jobId,
                    null, null);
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
            return new JobStatusDto(jobId, null, "UNKNOWN", 0, 0, 0, 0,
                    "No execution found for jobId=" + jobId,
                    null, null);
        }

        JobExecution execution = jobExplorer.getJobExecution(executionId);
        if (execution == null) {
            return new JobStatusDto(jobId, executionId, "UNKNOWN", 0, 0, 0, 0,
                    "Execution not available in repository",
                    null, null);
        }

        return toStatus(jobId, execution);
    }

    private JobStatusDto toStatus(String jobId, JobExecution execution) {
        long readCount = execution.getStepExecutions().stream().mapToLong(StepExecution::getReadCount).sum();
        long writeCount = execution.getStepExecutions().stream().mapToLong(StepExecution::getWriteCount).sum();
        long skipCount = execution.getStepExecutions().stream().mapToLong(StepExecution::getSkipCount).sum();

        String error = execution.getAllFailureExceptions().stream()
                .map(Throwable::getMessage)
                .filter(msg -> msg != null && !msg.isBlank())
                .findFirst()
                .orElse(null);

        int progress = progressPercent(execution.getStatus());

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

    private int progressPercent(BatchStatus status) {
        return switch (status) {
            case COMPLETED, FAILED, STOPPED, ABANDONED -> 100;
            case STARTING, STARTED -> 1;
            default -> 0;
        };
    }

    private Instant toInstant(java.time.LocalDateTime dateTime) {
        return Optional.ofNullable(dateTime)
                .map(dt -> dt.atZone(ZoneId.systemDefault()).toInstant())
                .orElse(null);
    }
}

