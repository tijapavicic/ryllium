# How to Run Ryllium

A step-by-step guide to build, run, and manually test the Ryllium chunked file upload pipeline.

---

## Prerequisites

- **Java 17+** (verify: `java -version`)
- **Maven** (verify: `mvn -v`)
- **Docker & Docker Compose** (for MongoDB)
- **curl** or similar HTTP client for testing

---

## 1. Start MongoDB

```bash
docker compose up -d mongo
```

Verify MongoDB is running:

```bash
docker ps | grep ryllium-mongo
# or
docker compose logs mongo
```

---

## 2. Build All Modules

```bash
mvn -B clean verify
```

This builds:
- `client-adapter-common-1.0-SNAPSHOT.jar`
- `api-gateway-1.0-SNAPSHOT.jar`
- `batch-processor-1.0-SNAPSHOT.jar`
- `data-persister-1.0-SNAPSHOT.jar`

---

## 3a. Start All Services with Docker Compose (Recommended)

Build and start the entire stack (includes frontend):

```bash
# Build JARs
mvn -B clean package -DskipTests

# Start everything
docker compose up -d --build

# Check status
docker compose ps
```

**Frontend URL:**
```
http://localhost:3000
```

Check all services are healthy:

```bash
docker compose ps
docker compose logs -f
```

Stop all services:

```bash
docker compose down
```

---

## 3b. Start Services Manually (3 Terminals)

Start in **this order** (dependency order):

**Terminal 1 — Data Persister (:8082)**
```bash
java -jar data-persister/target/data-persister-1.0-SNAPSHOT.jar
```

**Terminal 2 — Batch Processor (:8081)**
```bash
java -jar batch-processor/target/batch-processor-1.0-SNAPSHOT.jar
```

**Terminal 3 — API Gateway (:8080)**
```bash
java -jar api-gateway/target/api-gateway-1.0-SNAPSHOT.jar
```

---

## 4. Start Frontend (Optional)

```bash
python3 -m http.server 3000 --directory frontend
```

**Open in browser:**
```
http://localhost:3000
```

Or open directly:
```bash
open http://localhost:3000
```

---

## 5. Generate Test Data

### Pre-generated Test Files

The `test-data/` folder contains:
- `small-test.csv` — 10 rows (~1.5 KB) for quick tests
- `large-test.csv` — 100,000 rows (~14 MB) for load testing

### Generate Custom CSV Files

```bash
# Generate 100,000 rows (default)
python3 test-data/generate-csv.py

# Generate custom row count
python3 test-data/generate-csv.py test-data/huge-test.csv 500000
```

### Automated Upload Test

```bash
# Test with large file
./test-data/test-upload.sh test-data/large-test.csv

# Test with small file
./test-data/test-upload.sh test-data/small-test.csv
```

---

## 6. Manual Testing with curl

### Create a Quick Test CSV File

```bash
cat > /tmp/test-data.csv << 'EOF'
id,name,email,amount
1,Alice,alice@example.com,100.50
2,Bob,bob@example.com,200.75
3,Charlie,charlie@example.com,350.00
4,Diana,diana@example.com,425.25
5,Eve,eve@example.com,999.99
EOF
```

---

### 5.1 Initialize Upload Session

**Request:**
```bash
curl -X POST http://localhost:8080/api/upload/init \
  -H "Content-Type: application/json" \
  -d '{
    "filename": "test-data.csv",
    "totalBytes": 215,
    "contentType": "text/csv"
  }'
```

**Expected Response:**
```json
{
  "uploadId": "a1b2c3d4-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
  "recommendedChunkSizeBytes": 8388608
}
```

Save the `uploadId` for subsequent requests:
```bash
export UPLOAD_ID="<paste-uploadId-here>"
```

---

### 5.2 Upload Chunk(s)

**Request (single chunk for small files):**
```bash
curl -X POST "http://localhost:8080/api/upload/${UPLOAD_ID}/chunk?chunkIndex=0" \
  -H "Content-Type: application/octet-stream" \
  --data-binary @/tmp/test-data.csv
```

**Expected Response:** `202 Accepted` (empty body)

---

### 5.3 Finalize Upload & Start Batch Job

**Request:**
```bash
curl -X POST "http://localhost:8080/api/upload/${UPLOAD_ID}/finalize?filename=test-data.csv&totalBytes=215"
```

**Expected Response:**
```json
{
  "jobId": "a1b2c3d4-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
  "batchExecutionId": 1,
  "status": "STARTING",
  "readCount": 0,
  "writeCount": 0,
  "skipCount": 0,
  "progressPercent": 0,
  "errorMessage": null,
  "startTime": "2026-04-09T10:00:00Z",
  "endTime": null
}
```

---

### 5.4 Poll Job Status

**Request:**
```bash
curl http://localhost:8080/api/jobs/${UPLOAD_ID}/status
```

**Expected Response (in progress):**
```json
{
  "jobId": "a1b2c3d4-...",
  "batchExecutionId": 1,
  "status": "STARTED",
  "readCount": 3,
  "writeCount": 3,
  "skipCount": 0,
  "progressPercent": 60,
  "errorMessage": null,
  "startTime": "2026-04-09T10:00:00Z",
  "endTime": null
}
```

**Expected Response (completed):**
```json
{
  "jobId": "a1b2c3d4-...",
  "batchExecutionId": 1,
  "status": "COMPLETED",
  "readCount": 5,
  "writeCount": 5,
  "skipCount": 0,
  "progressPercent": 100,
  "errorMessage": null,
  "startTime": "2026-04-09T10:00:00Z",
  "endTime": "2026-04-09T10:00:05Z"
}
```

---

### 5.5 SSE Progress Stream

**Request (streams events until job completes):**
```bash
curl -N http://localhost:8080/api/jobs/${UPLOAD_ID}/progress
```

**Expected Output (Server-Sent Events):**
```
event: progress
data: {"jobId":"a1b2c3d4-...","status":"STARTED","progressPercent":20,...}

event: progress
data: {"jobId":"a1b2c3d4-...","status":"STARTED","progressPercent":60,...}

event: progress
data: {"jobId":"a1b2c3d4-...","status":"COMPLETED","progressPercent":100,...}
```

Press `Ctrl+C` to stop listening.

---

## 6. Direct Service Testing (Bypass Gateway)

### 6.1 Batch Processor — Direct Chunk Upload

```bash
curl -X POST "http://localhost:8081/api/batch/chunk/test-upload-123?chunkIndex=0" \
  -H "Content-Type: application/octet-stream" \
  --data-binary @/tmp/test-data.csv
```

### 6.2 Batch Processor — Finalize

```bash
curl -X POST "http://localhost:8081/api/batch/finalize/test-upload-123?filename=test-data.csv&totalBytes=215"
```

### 6.3 Batch Processor — Job Status

```bash
curl http://localhost:8081/api/batch/status/test-upload-123
```

---

### 6.4 Data Persister — Direct Bulk Insert

**Request:**
```bash
curl -X POST http://localhost:8082/api/persist/batch \
  -H "Content-Type: application/json" \
  -d '{
    "jobId": "manual-test-001",
    "records": [
      {
        "jobId": "manual-test-001",
        "lineNumber": 1,
        "fields": {
          "id": "1",
          "name": "Test User",
          "email": "test@example.com",
          "amount": "99.99"
        }
      },
      {
        "jobId": "manual-test-001",
        "lineNumber": 2,
        "fields": {
          "id": "2",
          "name": "Another User",
          "email": "another@example.com",
          "amount": "150.00"
        }
      }
    ]
  }'
```

**Expected Response:**
```json
{
  "persisted": 2,
  "failed": 0
}
```

### 6.5 Data Persister — Delete Job Data

```bash
curl -X DELETE http://localhost:8082/api/persist/job/manual-test-001
```

**Expected Response:** `204 No Content`

---

## 7. Verify Data in MongoDB

```bash
docker exec -it ryllium-mongo mongosh ryllium --eval "db.data_records.find().pretty()"
```

Or count records:

```bash
docker exec -it ryllium-mongo mongosh ryllium --eval "db.data_records.countDocuments()"
```

---

## 8. Multi-Chunk Upload Test (Large File Simulation)

Create a larger test file:

```bash
# Generate 10,000 rows (~500KB)
echo "id,name,email,amount" > /tmp/large-test.csv
for i in $(seq 1 10000); do
  echo "$i,User$i,user$i@example.com,$((RANDOM % 1000)).$((RANDOM % 100))"
done >> /tmp/large-test.csv

FILE_SIZE=$(wc -c < /tmp/large-test.csv | tr -d ' ')
echo "File size: $FILE_SIZE bytes"
```

Upload in chunks:

```bash
# Init
RESPONSE=$(curl -s -X POST http://localhost:8080/api/upload/init \
  -H "Content-Type: application/json" \
  -d "{\"filename\": \"large-test.csv\", \"totalBytes\": $FILE_SIZE, \"contentType\": \"text/csv\"}")

UPLOAD_ID=$(echo $RESPONSE | grep -o '"uploadId":"[^"]*' | cut -d'"' -f4)
echo "Upload ID: $UPLOAD_ID"

# Upload as single chunk (for files < 64MB)
curl -X POST "http://localhost:8080/api/upload/${UPLOAD_ID}/chunk?chunkIndex=0" \
  -H "Content-Type: application/octet-stream" \
  --data-binary @/tmp/large-test.csv

# Finalize
curl -X POST "http://localhost:8080/api/upload/${UPLOAD_ID}/finalize?filename=large-test.csv&totalBytes=$FILE_SIZE"

# Watch progress
curl -N "http://localhost:8080/api/jobs/${UPLOAD_ID}/progress"
```

---

## 9. Cleanup

```bash
# Stop services (Ctrl+C in each terminal)

# Stop MongoDB
docker compose down

# Remove test files
rm -f /tmp/test-data.csv /tmp/large-test.csv

# Remove MongoDB data (optional)
docker compose down -v
```

---

## Ports Summary

| Service         | Port  | Health Check                     |
|-----------------|-------|----------------------------------|
| API Gateway     | 8080  | `curl http://localhost:8080/actuator/health` |
| Batch Processor | 8081  | `curl http://localhost:8081/actuator/health` |
| Data Persister  | 8082  | `curl http://localhost:8082/actuator/health` |
| MongoDB         | 27017 | `docker compose ps`              |

---

## Troubleshooting

| Issue | Solution |
|-------|----------|
| `Connection refused` on 8081/8082 | Start services in order: persister → batch → gateway |
| `MongoSocketOpenException` | Run `docker compose up -d` first |
| Job stuck at `STARTING` | Check batch-processor logs for CSV parsing errors |
| `415 Unsupported Media Type` | Ensure chunk upload uses `Content-Type: application/octet-stream` |
| Empty SSE stream | Verify jobId matches the uploadId from init response |

---

## Error Handling

All services return standardized error responses for debugging and frontend display.

### Error Response Format

```json
{
  "errorCode": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "details": [
    "filename: must not be blank",
    "totalBytes: must be positive"
  ],
  "path": "/api/upload/init",
  "timestamp": "2026-04-09T12:00:00Z",
  "traceId": "a1b2c3d4"
}
```

The `traceId` is an 8-character identifier for correlating errors across services in logs.

### Common Error Codes

| Error Code | HTTP Status | Description |
|------------|-------------|-------------|
| `UPLOAD_NOT_FOUND` | 404 | Upload session not found or expired |
| `FILE_TOO_LARGE` | 400 | File exceeds maximum allowed size |
| `INVALID_CHUNK_INDEX` | 400 | Chunk index out of order or duplicate |
| `UPLOAD_ALREADY_FINALIZED` | 400 | Cannot add chunks after finalization |
| `CHUNK_FORWARD_FAILED` | 500 | Failed to stream chunk to batch processor |
| `JOB_START_FAILED` | 500 | Spring Batch job could not be started |
| `JOB_NOT_FOUND` | 404 | Job with given ID not found |
| `JOB_ALREADY_RUNNING` | 409 | Job is already running; cannot restart |
| `CSV_PARSE_ERROR` | 400 | Error parsing CSV row |
| `PERSISTENCE_FAILED` | 500 | MongoDB connection or write failure |
| `DUPLICATE_RECORD` | 409 | Duplicate record detected |
| `SERVICE_UNAVAILABLE` | 503 | Downstream service unavailable |
| `SERVICE_TIMEOUT` | 504 | Timeout communicating with downstream service |
| `VALIDATION_FAILED` | 400 | Request body validation failed |
| `MISSING_PARAMETER` | 400 | Required parameter is missing |
| `INVALID_PARAMETER` | 400 | Invalid parameter value |
| `INTERNAL_ERROR` | 500 | Unexpected internal server error |

### Error Testing Examples

**Test validation error:**
```bash
curl -X POST http://localhost:8080/api/upload/init \
  -H "Content-Type: application/json" \
  -d '{"filename": "", "totalBytes": -1}'
```

**Expected Response (400):**
```json
{
  "errorCode": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "details": [
    "filename: must not be blank",
    "totalBytes: must be positive"
  ],
  "path": "/api/upload/init",
  "timestamp": "2026-04-09T12:00:00Z"
}
```

**Test missing parameter:**
```bash
curl -X POST "http://localhost:8080/api/upload/test-123/finalize?filename=test.csv"
```

**Expected Response (400):**
```json
{
  "errorCode": "MISSING_PARAMETER",
  "message": "Required parameter 'totalBytes' is missing",
  "path": "/api/upload/test-123/finalize",
  "timestamp": "2026-04-09T12:00:00Z"
}
```

**Test service unavailable (stop batch-processor first):**
```bash
curl -X POST "http://localhost:8080/api/upload/test-123/chunk?chunkIndex=0" \
  -H "Content-Type: application/octet-stream" \
  --data-binary @/tmp/test-data.csv
```

**Expected Response (503):**
```json
{
  "errorCode": "SERVICE_UNAVAILABLE",
  "message": "Unable to connect to backend service. Please try again later.",
  "path": "/api/upload/test-123/chunk",
  "timestamp": "2026-04-09T12:00:00Z"
}
```

### Frontend Error Display

The frontend displays detailed error information including:
- Error code badge (red)
- HTTP status code
- Error message
- List of validation details (if any)

Errors are shown in a styled panel below the progress bar.

