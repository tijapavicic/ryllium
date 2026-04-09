package com.example.ryllium.persister.repository;

import com.example.ryllium.persister.model.DataRecord;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface DataRecordRepository extends MongoRepository<DataRecord, String> {

    /** Delete all records belonging to a job — used for failure cleanup. */
    void deleteAllByJobId(String jobId);

    /** Count records for a job — used in health/status checks. */
    long countByJobId(String jobId);
}

