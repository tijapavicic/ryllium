# AGENTS.md - Ryllium

## Big Picture

Ryllium is a Java 17 Maven multi-module project for ingesting very large files
(with chunked HTTP uploads), processing them with Spring Batch, and persisting
records into MongoDB.

Flow: `frontend` -> `api-gateway` -> `batch-processor` -> `data-persister` -> MongoDB.

- No Kafka
- No WebFlux
- Blocking Spring MVC + Spring Batch + OpenFeign

## Modules

- `client-adapter-common`: shared DTOs + Feign clients (`com.example.ryllium.common`).
- `api-gateway`: browser-facing API (`com.example.ryllium.gateway`).
- `batch-processor`: receives chunks, runs Spring Batch (`com.example.ryllium.batch`).
- `data-persister`: MongoDB bulk persistence (`com.example.ryllium.persister`).
- `frontend/`: static Web Components app used for manual testing.

## Build and Run

Use the system Maven binary.

```bash
mvn -B clean verify
```

Start MongoDB:

```bash
docker compose up -d
```

Service ports:
- `api-gateway`: `8080`
- `batch-processor`: `8081`
- `data-persister`: `8082`
- MongoDB: `27017`

## Key Endpoints

- Gateway upload init: `POST /api/upload/init`
- Gateway upload chunk: `POST /api/upload/{uploadId}/chunk?chunkIndex=N`
- Gateway finalize: `POST /api/upload/{uploadId}/finalize`
- Gateway SSE: `GET /api/jobs/{jobId}/progress`
- Batch receive chunk: `POST /api/batch/chunk/{uploadId}?chunkIndex=N`
- Batch finalize/start: `POST /api/batch/finalize/{uploadId}`
- Persister bulk write: `POST /api/persist/batch`

## Conventions and Patterns

- Keep package roots under `com.example.ryllium`.
- Keep DTOs and service-to-service contracts in `client-adapter-common`.
- For large payloads, stream request bodies (`InputStream`) and avoid full buffering.
- Batch writes should use chunking (`chunk(500)`) and bulk Mongo operations.
- Frontend should upload sequential chunks and consume progress via SSE.

## Exception Handling

All services use a centralized exception handling framework from `client-adapter-common`.
See `docs/EXCEPTION_HANDLING.md` for the full developer guide.

Key points:
- All business exceptions extend `RylliumException` with an `ErrorCodes` enum value.
- Each service has a `GlobalExceptionHandler` extending `BaseExceptionHandler`.
- Error responses are consistent across all services with trace IDs for correlation.
- Domain-specific exceptions: `UploadException`, `BatchJobException`, `PersistenceException`.

## Files to Read First

- `ARCHITECTURE.md`
- `README.md`
- `docs/EXCEPTION_HANDLING.md`
- `batch-processor/src/main/java/com/example/ryllium/batch/config/BatchConfig.java`
- `api-gateway/src/main/java/com/example/ryllium/gateway/api/UploadController.java`
- `data-persister/src/main/java/com/example/ryllium/persister/api/PersistController.java`
