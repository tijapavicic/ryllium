package com.example.ryllium.batch.job;

import com.example.ryllium.common.client.DataPersisterClient;
import com.example.ryllium.common.dto.DataRecordDto;
import com.example.ryllium.common.dto.PersistBatchRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

/**
 * Writes each batch chunk to data-persister via Feign.
 */
@Component
@StepScope
@RequiredArgsConstructor
public class RecordPersistingWriter implements ItemWriter<DataRecordDto> {

    private final DataPersisterClient dataPersisterClient;

    @Value("#{jobParameters['jobId']}")
    private String jobId;

    @Override
    public void write(Chunk<? extends DataRecordDto> chunk) {
        PersistBatchRequest request = new PersistBatchRequest(jobId, new ArrayList<>(chunk.getItems()));
        dataPersisterClient.persistBatch(request);
    }
}

