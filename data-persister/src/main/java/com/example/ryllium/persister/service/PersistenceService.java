package com.example.ryllium.persister.service;

import com.example.ryllium.common.dto.DataRecordDto;
import com.example.ryllium.common.dto.PersistBatchRequest;
import com.example.ryllium.common.dto.PersistBatchResponse;
import com.example.ryllium.persister.model.DataRecord;
import com.example.ryllium.persister.repository.DataRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles bulk inserts and deletions for batch job data.
 *
 * <p>Uses {@link MongoTemplate#bulkOps} for a single round-trip per chunk,
 * which is ~10x faster than individual {@code save()} calls.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PersistenceService {

    private final MongoTemplate mongoTemplate;
    private final DataRecordRepository repository;

    /**
     * Bulk-insert all records in the request.
     * MongoDB unordered bulk write is used so a single bad record does not
     * abort the entire batch.
     */
    public PersistBatchResponse bulkPersist(PersistBatchRequest request) {
        List<DataRecord> docs = request.records().stream()
                .map(dto -> toDocument(dto, request.jobId()))
                .toList();

        int persisted = 0;
        int failed    = 0;

        try {
            BulkOperations ops = mongoTemplate.bulkOps(
                    BulkOperations.BulkMode.UNORDERED, DataRecord.class);
            docs.forEach(ops::insert);
            var result = ops.execute();
            persisted = result.getInsertedCount();
            failed    = docs.size() - persisted;
        } catch (Exception ex) {
            log.error("Bulk insert error for job {}: {}", request.jobId(), ex.getMessage(), ex);
            failed = docs.size();
        }

        log.debug("job={} persisted={} failed={}", request.jobId(), persisted, failed);
        return new PersistBatchResponse(persisted, failed);
    }

    /** Remove every record associated with a given job (failure / re-run cleanup). */
    public void deleteByJobId(String jobId) {
        log.info("Deleting all records for job {}", jobId);
        repository.deleteAllByJobId(jobId);
    }

    // -------------------------------------------------------------------------

    private DataRecord toDocument(DataRecordDto dto, String jobId) {
        return DataRecord.builder()
                .jobId(jobId)
                .lineNumber(dto.lineNumber())
                .fields(dto.fields())
                .build();
    }
}

