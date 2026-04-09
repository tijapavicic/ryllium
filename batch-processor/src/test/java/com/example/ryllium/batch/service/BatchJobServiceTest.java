package com.example.ryllium.batch.service;

import com.example.ryllium.common.dto.JobStatusDto;
import com.example.ryllium.common.exception.BatchJobException;
import com.example.ryllium.common.exception.ServiceCommunicationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.batch.core.*;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.repository.JobRestartException;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for BatchJobService.
 * Tests error message extraction and job status reporting.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("BatchJobService")
class BatchJobServiceTest {

    private static final String JOB_ID = "test-job-123";

    @Mock
    private JobLauncher jobLauncher;

    @Mock
    private JobExplorer jobExplorer;

    @Mock
    private Job uploadProcessingJob;

    @Mock
    private UploadStorageService uploadStorageService;

    private BatchJobService batchJobService;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        batchJobService = new BatchJobService(jobLauncher, jobExplorer, uploadProcessingJob, uploadStorageService);
    }

    @Nested
    @DisplayName("Job Launch - Error Propagation")
    class JobLaunchErrorPropagation {

        @Test
        @DisplayName("should throw BatchJobException when upload file not found")
        void finalizeAndLaunch_FileNotFound_ThrowsBatchJobException() throws Exception {
            Path nonExistentFile = tempDir.resolve("missing.csv");
            when(uploadStorageService.getUploadFile(JOB_ID)).thenReturn(nonExistentFile);

            assertThatThrownBy(() -> batchJobService.finalizeAndLaunch(JOB_ID, "test.csv", 1000))
                    .isInstanceOf(BatchJobException.class)
                    .satisfies(ex -> {
                        BatchJobException bex = (BatchJobException) ex;
                        assertThat(bex.getErrorCodeName()).isEqualTo("JOB_NOT_FOUND");
                        assertThat(bex.getJobId()).isEqualTo(JOB_ID);
                    });
        }

        @Test
        @DisplayName("should successfully launch job when file exists")
        void finalizeAndLaunch_FileExists_LaunchesJob() throws Exception {
            Path uploadFile = tempDir.resolve("test.csv");
            Files.writeString(uploadFile, "test data");
            when(uploadStorageService.getUploadFile(JOB_ID)).thenReturn(uploadFile);

            JobExecution mockExecution = createMockExecution(BatchStatus.STARTED);
            when(jobLauncher.run(any(), any())).thenReturn(mockExecution);

            JobStatusDto status = batchJobService.finalizeAndLaunch(JOB_ID, "test.csv", 1000);

            assertThat(status).isNotNull();
            assertThat(status.jobId()).isEqualTo(JOB_ID);
            assertThat(status.status()).isEqualTo("STARTED");
        }
    }

    @Nested
    @DisplayName("Job Status - Error Message Extraction")
    class JobStatusErrorMessageExtraction {

        @Test
        @DisplayName("should throw BatchJobException when job not found")
        void getStatus_JobNotFound_ThrowsBatchJobException() {
            // No execution registered

            assertThatThrownBy(() -> batchJobService.getStatus(JOB_ID))
                    .isInstanceOf(BatchJobException.class)
                    .satisfies(ex -> {
                        BatchJobException bex = (BatchJobException) ex;
                        assertThat(bex.getErrorCodeName()).isEqualTo("JOB_NOT_FOUND");
                    });
        }

        @Test
        @DisplayName("should extract error message from RylliumException in failure")
        void getStatus_FailedWithRylliumException_ExtractsMessage() throws Exception {
            // Set up execution tracking
            Map<String, Long> execMap = new ConcurrentHashMap<>();
            execMap.put(JOB_ID, 1L);
            ReflectionTestUtils.setField(batchJobService, "jobExecutionsByJobId", execMap);

            JobExecution execution = createMockExecution(BatchStatus.FAILED);
            BatchJobException cause = BatchJobException.csvParseError(JOB_ID, 42, "Invalid date format");
            when(execution.getAllFailureExceptions()).thenReturn(List.of(cause));
            when(jobExplorer.getJobExecution(1L)).thenReturn(execution);

            JobStatusDto status = batchJobService.getStatus(JOB_ID);

            assertThat(status.status()).isEqualTo("FAILED");
            assertThat(status.errorMessage())
                    .contains("CSV_PARSE_ERROR")
                    .contains("Invalid date format");
        }

        @Test
        @DisplayName("should extract error message from ServiceCommunicationException")
        void getStatus_FailedWithServiceException_ExtractsMessage() throws Exception {
            Map<String, Long> execMap = new ConcurrentHashMap<>();
            execMap.put(JOB_ID, 1L);
            ReflectionTestUtils.setField(batchJobService, "jobExecutionsByJobId", execMap);

            JobExecution execution = createMockExecution(BatchStatus.FAILED);
            ServiceCommunicationException cause = ServiceCommunicationException.unavailable("data-persister");
            when(execution.getAllFailureExceptions()).thenReturn(List.of(cause));
            when(jobExplorer.getJobExecution(1L)).thenReturn(execution);

            JobStatusDto status = batchJobService.getStatus(JOB_ID);

            assertThat(status.errorMessage())
                    .contains("SERVICE_UNAVAILABLE")
                    .contains("data-persister");
        }

        @Test
        @DisplayName("should extract root cause from nested exceptions")
        void getStatus_NestedRylliumException_ExtractsMessage() throws Exception {
            Map<String, Long> execMap = new ConcurrentHashMap<>();
            execMap.put(JOB_ID, 1L);
            ReflectionTestUtils.setField(batchJobService, "jobExecutionsByJobId", execMap);

            JobExecution execution = createMockExecution(BatchStatus.FAILED);
            // Nest the RylliumException inside a wrapper
            BatchJobException inner = BatchJobException.csvParseError(JOB_ID, 10, "Unclosed quote");
            RuntimeException wrapper = new RuntimeException("Processing failed", inner);
            when(execution.getAllFailureExceptions()).thenReturn(List.of(wrapper));
            when(jobExplorer.getJobExecution(1L)).thenReturn(execution);

            JobStatusDto status = batchJobService.getStatus(JOB_ID);

            assertThat(status.errorMessage())
                    .contains("CSV_PARSE_ERROR")
                    .contains("Unclosed quote");
        }

        @Test
        @DisplayName("should format generic exceptions with type and message")
        void getStatus_GenericException_FormatsTypeAndMessage() throws Exception {
            Map<String, Long> execMap = new ConcurrentHashMap<>();
            execMap.put(JOB_ID, 1L);
            ReflectionTestUtils.setField(batchJobService, "jobExecutionsByJobId", execMap);

            JobExecution execution = createMockExecution(BatchStatus.FAILED);
            IllegalArgumentException cause = new IllegalArgumentException("Invalid parameter value");
            when(execution.getAllFailureExceptions()).thenReturn(List.of(cause));
            when(jobExplorer.getJobExecution(1L)).thenReturn(execution);

            JobStatusDto status = batchJobService.getStatus(JOB_ID);

            assertThat(status.errorMessage())
                    .contains("IllegalArgument")
                    .contains("Invalid parameter value");
        }

        @Test
        @DisplayName("should return null error message for successful jobs")
        void getStatus_Completed_NoErrorMessage() throws Exception {
            Map<String, Long> execMap = new ConcurrentHashMap<>();
            execMap.put(JOB_ID, 1L);
            ReflectionTestUtils.setField(batchJobService, "jobExecutionsByJobId", execMap);

            JobExecution execution = createMockExecution(BatchStatus.COMPLETED);
            when(jobExplorer.getJobExecution(1L)).thenReturn(execution);

            JobStatusDto status = batchJobService.getStatus(JOB_ID);

            assertThat(status.status()).isEqualTo("COMPLETED");
            assertThat(status.errorMessage()).isNull();
        }

        @Test
        @DisplayName("should truncate very long error messages")
        void getStatus_VeryLongMessage_Truncates() throws Exception {
            Map<String, Long> execMap = new ConcurrentHashMap<>();
            execMap.put(JOB_ID, 1L);
            ReflectionTestUtils.setField(batchJobService, "jobExecutionsByJobId", execMap);

            JobExecution execution = createMockExecution(BatchStatus.FAILED);
            String longMessage = "x".repeat(500);
            RuntimeException cause = new RuntimeException(longMessage);
            when(execution.getAllFailureExceptions()).thenReturn(List.of(cause));
            when(jobExplorer.getJobExecution(1L)).thenReturn(execution);

            JobStatusDto status = batchJobService.getStatus(JOB_ID);

            assertThat(status.errorMessage().length()).isLessThan(250);
            assertThat(status.errorMessage()).endsWith("...");
        }
    }

    @Nested
    @DisplayName("Progress Calculation")
    class ProgressCalculation {

        @Test
        @DisplayName("should return 100% for completed job")
        void getStatus_Completed_Returns100Percent() throws Exception {
            Map<String, Long> execMap = new ConcurrentHashMap<>();
            execMap.put(JOB_ID, 1L);
            ReflectionTestUtils.setField(batchJobService, "jobExecutionsByJobId", execMap);

            JobExecution execution = createMockExecution(BatchStatus.COMPLETED);
            when(jobExplorer.getJobExecution(1L)).thenReturn(execution);

            JobStatusDto status = batchJobService.getStatus(JOB_ID);

            assertThat(status.progressPercent()).isEqualTo(100);
        }

        @Test
        @DisplayName("should return 100% for failed job (terminal state)")
        void getStatus_Failed_Returns100Percent() throws Exception {
            Map<String, Long> execMap = new ConcurrentHashMap<>();
            execMap.put(JOB_ID, 1L);
            ReflectionTestUtils.setField(batchJobService, "jobExecutionsByJobId", execMap);

            JobExecution execution = createMockExecution(BatchStatus.FAILED);
            when(execution.getAllFailureExceptions()).thenReturn(Collections.emptyList());
            when(jobExplorer.getJobExecution(1L)).thenReturn(execution);

            JobStatusDto status = batchJobService.getStatus(JOB_ID);

            assertThat(status.progressPercent()).isEqualTo(100);
        }

        @Test
        @DisplayName("should return 0% for starting job")
        void getStatus_Starting_Returns0Percent() throws Exception {
            Map<String, Long> execMap = new ConcurrentHashMap<>();
            execMap.put(JOB_ID, 1L);
            ReflectionTestUtils.setField(batchJobService, "jobExecutionsByJobId", execMap);

            JobExecution execution = createMockExecution(BatchStatus.STARTING);
            when(jobExplorer.getJobExecution(1L)).thenReturn(execution);

            JobStatusDto status = batchJobService.getStatus(JOB_ID);

            assertThat(status.progressPercent()).isEqualTo(0);
        }
    }

    private JobExecution createMockExecution(BatchStatus status) {
        JobExecution execution = mock(JobExecution.class);
        when(execution.getId()).thenReturn(1L);
        when(execution.getStatus()).thenReturn(status);
        when(execution.getStartTime()).thenReturn(LocalDateTime.now());
        when(execution.getEndTime()).thenReturn(status.isRunning() ? null : LocalDateTime.now());
        
        StepExecution stepExecution = mock(StepExecution.class);
        when(stepExecution.getReadCount()).thenReturn(100L);
        when(stepExecution.getWriteCount()).thenReturn(100L);
        when(stepExecution.getSkipCount()).thenReturn(0L);
        when(stepExecution.getStatus()).thenReturn(status);
        when(stepExecution.getExitStatus()).thenReturn(ExitStatus.COMPLETED);
        
        when(execution.getStepExecutions()).thenReturn(Collections.singleton(stepExecution));
        when(execution.getAllFailureExceptions()).thenReturn(Collections.emptyList());
        
        return execution;
    }
}

