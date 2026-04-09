package com.example.ryllium.batch.job;

import com.example.ryllium.common.dto.DataRecordDto;
import org.springframework.batch.item.ItemProcessor;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Converts a CSV line to a generic DataRecordDto.
 */
public class CsvLineToRecordProcessor implements ItemProcessor<String, DataRecordDto> {

    private final String jobId;
    private final AtomicInteger lineCounter = new AtomicInteger(1);

    public CsvLineToRecordProcessor(String jobId) {
        this.jobId = jobId;
    }

    @Override
    public DataRecordDto process(String line) {
        String[] tokens = line.split(",", -1);
        Map<String, String> fields = new LinkedHashMap<>();
        for (int i = 0; i < tokens.length; i++) {
            fields.put("col" + (i + 1), tokens[i]);
        }
        return new DataRecordDto(jobId, lineCounter.incrementAndGet(), fields);
    }
}

