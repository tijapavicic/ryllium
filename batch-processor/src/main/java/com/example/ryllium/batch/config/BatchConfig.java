package com.example.ryllium.batch.config;

import com.example.ryllium.batch.job.CsvLineToRecordProcessor;
import com.example.ryllium.batch.job.RecordPersistingWriter;
import com.example.ryllium.common.dto.DataRecordDto;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.item.file.mapping.PassThroughLineMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class BatchConfig {

    @Bean
    public Job uploadProcessingJob(JobRepository jobRepository,
                                   Step uploadProcessingStep) {
        return new JobBuilder("uploadProcessingJob", jobRepository)
                .start(uploadProcessingStep)
                .build();
    }

    @Bean
    public Step uploadProcessingStep(JobRepository jobRepository,
                                     PlatformTransactionManager transactionManager,
                                     FlatFileItemReader<String> uploadFileReader,
                                     ItemProcessor<String, DataRecordDto> lineProcessor,
                                     RecordPersistingWriter writer) {

        return new StepBuilder("uploadProcessingStep", jobRepository)
                .<String, DataRecordDto>chunk(500, transactionManager)
                .reader(uploadFileReader)
                .processor(lineProcessor)
                .writer(writer)
                .build();
    }

    @Bean
    @StepScope
    public FlatFileItemReader<String> uploadFileReader(
            @Value("#{jobParameters['filePath']}") String filePath) {

        return new FlatFileItemReaderBuilder<String>()
                .name("uploadFileReader")
                .resource(new FileSystemResource(filePath))
                .lineMapper(new PassThroughLineMapper())
                .linesToSkip(1)
                .build();
    }

    @Bean
    @StepScope
    public ItemProcessor<String, DataRecordDto> lineProcessor(
            @Value("#{jobParameters['jobId']}") String jobId) {
        return new CsvLineToRecordProcessor(jobId);
    }
}

