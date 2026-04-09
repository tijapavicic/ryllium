package com.example.ryllium.persister.model;

import lombok.Builder;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

/**
 * One parsed record from a batch job, stored as a MongoDB document.
 * The {@code jobId} field is indexed to support fast bulk-deletes on failure.
 */
@Document(collection = "data_records")
@Data
@Builder
public class DataRecord {

    @Id
    private String id;

    @Indexed
    private String jobId;

    private int lineNumber;

    /** Flexible column map — schema-on-read approach for CSV payloads. */
    private Map<String, String> fields;

    @CreatedDate
    private Instant createdAt;
}

