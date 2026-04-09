
# Ryllium

Initial microservices scaffold for large file ingest without Kafka or WebFlux.

## Services

- `api-gateway` (`:8080`): receives browser requests, forwards chunks, exposes status/SSE.
- `batch-processor` (`:8081`): stores streamed chunks to temp file and runs Spring Batch job.
- `data-persister` (`:8082`): persists processed records to MongoDB with bulk operations.
- `client-adapter-common`: shared DTOs and OpenFeign clients.
- `frontend/`: vanilla Web Components app for chunk upload and progress view.

## Quick start

```bash
docker compose up -d
mvn -B clean verify
```

Start services (separate terminals):

```bash
java -jar data-persister/target/data-persister-1.0-SNAPSHOT.jar
java -jar batch-processor/target/batch-processor-1.0-SNAPSHOT.jar
java -jar api-gateway/target/api-gateway-1.0-SNAPSHOT.jar
```

Open frontend:

```bash
python3 -m http.server 3000 --directory frontend
open http://localhost:3000
```

## Main flow

1. Frontend `POST /api/upload/init`
2. Frontend streams chunks via `POST /api/upload/{uploadId}/chunk?chunkIndex=N`
3. Frontend `POST /api/upload/{uploadId}/finalize`
4. Gateway calls batch-processor `POST /api/batch/finalize/{uploadId}`
5. Spring Batch reads temp CSV and sends records to data-persister in chunks
6. Frontend subscribes to `GET /api/jobs/{jobId}/progress` (SSE)

