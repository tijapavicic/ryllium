# Ryllium — Architecture

## Overview

Ryllium streams large payloads (~3 GB) from a browser to MongoDB via a
microservices pipeline. HTTP chunked upload → API Gateway → Batch Processor
(Spring Batch) → Data Persister → MongoDB.

No Kafka. No WebFlux. Uses Spring MVC, Spring Batch 5, and `SseEmitter`.

---

## Component Map

```
┌─────────────────────────────────────────────────────────────────────┐
│  Browser (Web Components)                                           │
│  <file-uploader> → upload 64 MB chunks via fetch()                 │
│  <progress-tracker> → consumes SSE stream                          │
│  <job-status>     → renders completion / error state               │
└───────────┬──────────────────────────────────────────┬─────────────┘
            │ ① POST /api/upload/{id}/chunk            │ ② GET /api/jobs/{id}/progress
            ▼                                          ▼ (SSE)
┌───────────────────────────────────────────────────────────────────┐
│  api-gateway  :8080                                               │
│  UploadController  – receives chunks, forwards to batch service   │
│  SseController     – SseEmitter per jobId, polls batch status     │
└───────────┬───────────────────────────────────────────────────────┘
            │ ③ POST /api/batch/chunk/{id}
            │ ④ POST /api/batch/finalize/{id}
            ▼
┌───────────────────────────────────────────────────────────────────┐
│  batch-processor  :8081                                           │
│  ChunkReceiver    – writes incoming bytes to /tmp/{uploadId}.csv  │
│  JobLauncherSvc   – on finalise, submits Spring Batch Job         │
│  BatchConfig      – Job → Step:                                   │
│    FlatFileItemReader   (reads CSV line-by-line, 0 heap growth)   │
│    DataRecordProcessor  (validates + maps to DTO)                 │
│    DataPersisterWriter  (Feign → data-persister in 500-rec chunks)│
│  JobController    – GET /api/batch/status/{jobId}                 │
└───────────┬───────────────────────────────────────────────────────┘
            │ ⑤ POST /api/persist/batch  (Feign, 500 records/call)
            ▼
┌───────────────────────────────────────────────────────────────────┐
│  data-persister  :8082                                            │
│  PersistController – accepts PersistBatchRequest                  │
│  PersistenceService – MongoTemplate bulkOps, GridFS for blobs     │
│  DataRecord (document)                                            │
└───────────┬───────────────────────────────────────────────────────┘
            │ bulkWrite / GridFS store
            ▼
         MongoDB :27017
```

---

## Sequence Diagram

```
Browser          Gateway          BatchProcessor    DataPersister    MongoDB
   │                │                   │                │              │
   │──POST chunk 1─►│                   │                │              │
   │◄─202───────────│──POST chunk 1────►│                │              │
   │──POST chunk N─►│──POST chunk N────►│ append to      │              │
   │──POST finalize►│──POST finalize───►│ /tmp/{id}.csv  │              │
   │◄─202 {jobId}───│◄─202 {jobId}──────│                │              │
   │──SSE subscribe►│                   │                │              │
   │                │                   │ launch Job      │              │
   │                │   ┌──── Spring Batch step loop ────────────────┐  │
   │                │   │ read 500 rows → process → write            │  │
   │                │   │              ──POST /persist/batch─────────►  │
   │                │   │                              bulkWrite()──────►
   │                │   │                              ◄─OK─────────────│
   │                │   └─────────────────────────────────────────────┘  │
   │◄─SSE progress──│◄──GET status (polled every 2s)──│                │  │
   │◄─SSE COMPLETED─│                                  │                │  │
```

---

## Key Design Decisions

| Decision | Rationale |
|---|---|
| Browser chunks (64 MB) | Avoids single 3 GB HTTP timeout; enables progress UX |
| Gateway InputStream piping | Zero-copy forwarding — gateway never buffers full file |
| Temp file in batch-processor | Gives Spring Batch a seekable, restartable source |
| `FlatFileItemReader` | Reads one line at a time — O(1) heap w.r.t. file size |
| Feign REST (no Kafka) | Synchronous back-pressure; simpler ops |
| `SseEmitter` (no WebFlux) | Spring MVC; compatible with Spring Batch threading model |
| MongoDB `bulkWrite` | Single round-trip per 500-record chunk — ~10× faster than individual inserts |

---

## Ports & Modules

| Module | Port | Maven artifactId |
|---|---|---|
| API Gateway | 8080 | api-gateway |
| Batch Processor | 8081 | batch-processor |
| Data Persister | 8082 | data-persister |
| Common library | — | client-adapter-common |
| Frontend (static) | 3000 (dev server) | frontend/ |

---

## Running Locally

```bash
# 1 — start MongoDB
docker compose up -d mongo

# 2 — build all modules
mvn -B clean package -DskipTests

# 3 — start services (separate terminals or background)
java -jar data-persister/target/data-persister-1.0-SNAPSHOT.jar
java -jar batch-processor/target/batch-processor-1.0-SNAPSHOT.jar
java -jar api-gateway/target/api-gateway-1.0-SNAPSHOT.jar

# 4 — open frontend
open frontend/index.html          # or: npx serve frontend -l 3337
```

