# Exception Handling Guide for Ryllium Services

> **Audience:** Developers working on api-gateway, batch-processor, and data-persister services  
> **Last Updated:** April 2026  
> **Owner:** Platform Team

---

## Table of Contents

1. [Overview](#overview)
2. [Architecture Decision](#architecture-decision)
3. [Core Components](#core-components)
4. [How to Use in Your Service](#how-to-use-in-your-service)
5. [Error Response Contract](#error-response-contract)
6. [Service-Specific Exceptions](#service-specific-exceptions)
7. [Adding New Error Codes](#adding-new-error-codes)
8. [Best Practices](#best-practices)
9. [Troubleshooting](#troubleshooting)
10. [FAQ](#faq)

---

## Overview

Ryllium uses a **centralized exception handling framework** shared across all microservices. This ensures:

- ✅ **Consistent API error responses** for frontend developers
- ✅ **Type-safe error codes** via enum-based classification
- ✅ **Distributed tracing** through trace IDs in every error
- ✅ **Proper HTTP status codes** automatically mapped
- ✅ **DRY principle** - common handling logic is not duplicated

```
┌─────────────────────────────────────────────────────────────────┐
│                      client-adapter-common                       │
│  ┌─────────────┐  ┌──────────────────┐  ┌───────────────────┐  │
│  │ ErrorCodes  │  │ RylliumException │  │ BaseExceptionHdlr │  │
│  │   (enum)    │  │  (base class)    │  │   (abstract)      │  │
│  └──────┬──────┘  └────────┬─────────┘  └─────────┬─────────┘  │
│         │                  │                      │             │
└─────────┼──────────────────┼──────────────────────┼─────────────┘
          │                  │                      │
          ▼                  ▼                      ▼
┌─────────────────┐ ┌─────────────────┐ ┌──────────────────────┐
│   api-gateway   │ │ batch-processor │ │   data-persister     │
│ UploadException │ │ BatchJobExceptn │ │ PersistenceException │
│ GlobalExceptHdlr│ │ GlobalExceptHdlr│ │ GlobalExceptionHdlr  │
│ + Feign errors  │ │ + Spring Batch  │ │ + MongoDB errors     │
└─────────────────┘ └─────────────────┘ └──────────────────────┘
```

---

## Architecture Decision

### Why This Design?

| Requirement | Solution |
|-------------|----------|
| **Frontend expects uniform errors** | Single `ErrorResponse` record used everywhere |
| **Multiple services, one contract** | `ErrorCodes` enum in shared module |
| **Don't repeat validation handling** | `BaseExceptionHandler` with common handlers |
| **Allow service-specific errors** | Each service extends base handler |
| **Track errors across services** | `traceId` in every response |
| **Preserve downstream error context** | `ServiceCommunicationException` carries original info |

### Why Not Use `@ResponseStatus` Annotations?

We **avoided** `@ResponseStatus` on exception classes because:

1. **Same exception → different HTTP codes**: `UploadException` can be 400 (bad chunk) or 404 (not found)
2. **Centralized control**: We can change mappings without touching exception classes
3. **Rich responses**: We need more than just status code (traceId, details, path)

### Why Enums Instead of Strings for Error Codes?

Using `ErrorCodes` enum instead of string constants:

```java
// ❌ Fragile - typos compile fine
throw new RylliumException("UPLAD_NOT_FOUND", "...");

// ✅ Type-safe - typos don't compile
throw new RylliumException(ErrorCodes.UPLOAD_NOT_FOUND, "...");
```

Benefits:
- Compiler catches typos
- IDE autocomplete for all codes
- Single source of truth for HTTP status mapping
- Easy to find all usages via IDE

---

## Core Components

### 1. ErrorCodes Enum

**Location:** `client-adapter-common/src/main/java/com/example/ryllium/common/dto/ErrorCodes.java`

Maps every error code to:
- HTTP status code
- Category (for filtering/grouping)
- Default message

```java
public enum ErrorCodes {
    // UPLOAD category - used by api-gateway
    UPLOAD_NOT_FOUND(HttpStatus.NOT_FOUND, Category.UPLOAD, "Upload session not found"),
    FILE_TOO_LARGE(HttpStatus.BAD_REQUEST, Category.UPLOAD, "File exceeds maximum size"),
    
    // BATCH category - used by batch-processor  
    JOB_NOT_FOUND(HttpStatus.NOT_FOUND, Category.BATCH, "Job not found"),
    CSV_PARSE_ERROR(HttpStatus.BAD_REQUEST, Category.BATCH, "CSV parse error"),
    
    // PERSISTENCE category - used by data-persister
    PERSISTENCE_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, Category.PERSISTENCE, "DB operation failed"),
    
    // etc.
}
```

**Categories:**
| Category | Services | Description |
|----------|----------|-------------|
| `UPLOAD` | api-gateway | Chunk uploads, file validation |
| `BATCH` | batch-processor | Spring Batch jobs, CSV parsing |
| `PERSISTENCE` | data-persister | MongoDB operations |
| `SERVICE` | all | Inter-service communication |
| `VALIDATION` | all | Request validation |
| `INTERNAL` | all | Unexpected errors |

### 2. RylliumException (Base Class)

**Location:** `client-adapter-common/src/main/java/com/example/ryllium/common/exception/RylliumException.java`

All business exceptions extend this class:

```java
public class RylliumException extends RuntimeException {
    private final ErrorCodes errorCode;
    private final List<String> details;
    
    // Multiple constructors for flexibility
    public RylliumException(ErrorCodes errorCode) { ... }
    public RylliumException(ErrorCodes errorCode, String message) { ... }
    public RylliumException(ErrorCodes errorCode, String message, Throwable cause) { ... }
    public RylliumException(ErrorCodes errorCode, String message, List<String> details) { ... }
}
```

### 3. ErrorResponse Record

**Location:** `client-adapter-common/src/main/java/com/example/ryllium/common/dto/ErrorResponse.java`

The API contract returned to clients:

```json
{
  "errorCode": "UPLOAD_NOT_FOUND",
  "message": "Upload session 'abc123' not found",
  "details": null,
  "path": "/api/upload/abc123/chunk",
  "timestamp": "2026-04-10T14:30:00Z",
  "traceId": "a1b2c3d4"
}
```

Fields:
- `errorCode`: Machine-readable code (matches `ErrorCodes` enum name)
- `message`: Human-readable description
- `details`: List of validation errors (when applicable)
- `path`: Request URI that failed
- `timestamp`: When error occurred
- `traceId`: 8-char ID for log correlation

### 4. BaseExceptionHandler (Abstract)

**Location:** `client-adapter-common/src/main/java/com/example/ryllium/common/exception/BaseExceptionHandler.java`

Provides reusable handlers that services inherit:

| Handler Method | Exception Type | Use Case |
|----------------|----------------|----------|
| `handleRylliumException` | `RylliumException` | All business exceptions |
| `handleServiceCommunicationException` | `ServiceCommunicationException` | Inter-service failures |
| `handleConnectException` | `ConnectException` | Service unavailable |
| `handleValidationException` | `MethodArgumentNotValidException` | `@Valid` failures |
| `handleConstraintViolation` | `ConstraintViolationException` | `@Validated` param failures |
| `handleMissingParameter` | `MissingServletRequestParameterException` | Missing query params |
| `handleTypeMismatch` | `MethodArgumentTypeMismatchException` | Wrong param type |
| `handleMessageNotReadable` | `HttpMessageNotReadableException` | Malformed JSON |
| `handleGenericException` | `Exception` | Catch-all fallback |

---

## How to Use in Your Service

### Step 1: Create Your GlobalExceptionHandler

Each service creates a `GlobalExceptionHandler` that extends `BaseExceptionHandler`:

```java
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends BaseExceptionHandler {

    private static final String SERVICE_NAME = "Your Service Name";

    // Delegate to base class for RylliumException
    @ExceptionHandler(RylliumException.class)
    public ResponseEntity<ErrorResponse> handleRylliumException(
            RylliumException ex, HttpServletRequest request) {
        return super.handleRylliumException(ex, request);
    }

    // Add service-specific handlers below...
    
    // Catch-all for unexpected errors
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(
            Exception ex, HttpServletRequest request) {
        return super.handleGenericException(ex, request, SERVICE_NAME);
    }
}
```

### Step 2: Throw Domain-Specific Exceptions

Use factory methods for common scenarios:

```java
// In api-gateway
throw UploadException.notFound(uploadId);
throw UploadException.fileTooLarge(actualSize, maxSize);
throw UploadException.invalidChunkIndex(uploadId, expected, actual);

// In batch-processor
throw BatchJobException.notFound(jobId);
throw BatchJobException.alreadyRunning(jobId);
throw BatchJobException.csvParseError(jobId, lineNumber, reason);

// In data-persister
throw PersistenceException.failed("bulk insert", cause);
throw PersistenceException.duplicateKey(recordId);
```

Or construct directly:

```java
throw new UploadException(
    ErrorCodes.INVALID_CHUNK_INDEX,
    uploadId,
    String.format("Chunk %d is out of order", chunkIndex)
);
```

### Step 3: Add Service-Specific Exception Handlers

Example from **data-persister** handling MongoDB exceptions:

```java
@ExceptionHandler(DuplicateKeyException.class)
public ResponseEntity<ErrorResponse> handleDuplicateKey(
        DuplicateKeyException ex, HttpServletRequest request) {
    
    String traceId = generateTraceId();
    log.warn("[{}] Duplicate key: {}", traceId, ex.getMessage());
    
    ErrorResponse response = ErrorResponse.builder()
            .errorCode(ErrorCodes.DUPLICATE_RECORD)
            .message("Record already exists")
            .path(request.getRequestURI())
            .traceId(traceId)
            .build();
    
    return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
}
```

Example from **api-gateway** handling Feign exceptions:

```java
@ExceptionHandler(FeignException.class)
public ResponseEntity<ErrorResponse> handleFeignException(
        FeignException ex, HttpServletRequest request) {
    
    String serviceName = extractServiceName(ex.request().url());
    ServiceCommunicationException sce = new ServiceCommunicationException(
            serviceName, ex.status(), null,
            "Downstream error: " + ex.contentUTF8()
    );
    
    return super.handleServiceCommunicationException(sce, request);
}
```

---

## Error Response Contract

### Standard Response Format

Every error response follows this structure:

```typescript
interface ErrorResponse {
  errorCode: string;       // Always present, matches ErrorCodes enum
  message: string;         // Always present, human-readable
  details?: string[];      // Optional, for validation errors
  path: string;            // Always present, request URI
  timestamp: string;       // Always present, ISO-8601
  traceId: string;         // Always present, 8-char correlation ID
}
```

### HTTP Status Code Mapping

| Category | Error Codes | HTTP Status |
|----------|-------------|-------------|
| Client Errors | `VALIDATION_FAILED`, `MISSING_PARAMETER`, `INVALID_PARAMETER`, `FILE_TOO_LARGE`, `INVALID_CHUNK_INDEX`, `CSV_PARSE_ERROR`, `DATA_VALIDATION_FAILED`, `UNSUPPORTED_FILE_FORMAT` | 400 Bad Request |
| Not Found | `UPLOAD_NOT_FOUND`, `JOB_NOT_FOUND` | 404 Not Found |
| Conflict | `UPLOAD_ALREADY_FINALIZED`, `JOB_ALREADY_RUNNING`, `DUPLICATE_RECORD` | 409 Conflict |
| Server Errors | `CHUNK_FORWARD_FAILED`, `JOB_START_FAILED`, `PERSISTENCE_FAILED`, `INTERNAL_ERROR` | 500 Internal Server Error |
| Downstream | `DOWNSTREAM_ERROR` | 502 Bad Gateway |
| Unavailable | `SERVICE_UNAVAILABLE` | 503 Service Unavailable |
| Timeout | `SERVICE_TIMEOUT` | 504 Gateway Timeout |

---

## Service-Specific Exceptions

### api-gateway: UploadException

Used for chunk upload operations:

```java
// Factory methods
UploadException.notFound(uploadId);              // 404
UploadException.fileTooLarge(actualSize, max);   // 400
UploadException.invalidChunkIndex(id, exp, act); // 400  
UploadException.alreadyFinalized(uploadId);      // 409
UploadException.chunkForwardFailed(id, cause);   // 500
```

### batch-processor: BatchJobException

Used for Spring Batch operations:

```java
// Factory methods
BatchJobException.notFound(jobId);                    // 404
BatchJobException.alreadyRunning(jobId);              // 409
BatchJobException.startFailed(jobId, cause);          // 500
BatchJobException.csvParseError(jobId, line, reason); // 400
```

### data-persister: PersistenceException

Used for MongoDB operations:

```java
// Factory methods
PersistenceException.failed(operation, cause);    // 500
PersistenceException.duplicateKey(recordId);      // 409
PersistenceException.validationFailed(errors);    // 400
```

### All Services: ServiceCommunicationException

Used when calling other Ryllium services:

```java
// Factory methods
ServiceCommunicationException.timeout("batch-processor");     // 504
ServiceCommunicationException.unavailable("data-persister");  // 503

// With downstream error info
new ServiceCommunicationException(
    "batch-processor",   // service name
    500,                 // downstream status
    "JOB_START_FAILED",  // downstream error code
    "Failed to start job"
);
```

---

## Adding New Error Codes

### When to Add a New Code

Add a new `ErrorCode` when you have:
- A distinct failure scenario needing its own HTTP status
- A client-actionable error (frontend needs to handle it differently)
- An error that should be tracked/monitored separately

**Don't add a new code** for:
- Variations of the same error (use message instead)
- Internal implementation details
- Temporary/debugging errors

### Steps to Add

1. **Add to ErrorCodes enum** in `client-adapter-common`:

```java
// In ErrorCodes.java, add under appropriate category section
MY_NEW_ERROR(HttpStatus.BAD_REQUEST, Category.BATCH, "Description here"),
```

2. **Add factory method** to domain exception (if applicable):

```java
// In BatchJobException.java
public static BatchJobException myNewError(String context) {
    return new BatchJobException(ErrorCodes.MY_NEW_ERROR, 
            String.format("My new error occurred: %s", context));
}
```

3. **Update tests** in `ErrorCodesTest.java`:

```java
@Test
void myNewErrorTest() {
    assertEquals(HttpStatus.BAD_REQUEST, ErrorCodes.MY_NEW_ERROR.getHttpStatus());
    assertEquals(ErrorCodes.Category.BATCH, ErrorCodes.MY_NEW_ERROR.getCategory());
}
```

4. **Update expected count**:

```java
// In ErrorCodesTest.java
int expectedCount = 21; // Was 20, now 21
```

5. **Notify frontend team** if they need to handle it specially.

---

## Best Practices

### ✅ DO

```java
// Use factory methods for consistency
throw UploadException.notFound(uploadId);

// Include context in messages
throw new BatchJobException(ErrorCodes.CSV_PARSE_ERROR,
    String.format("Invalid date format at line %d: '%s'", lineNum, value));

// Log with trace ID
log.error("[{}] Failed to process: {}", traceId, e.getMessage(), e);

// Preserve original exception
throw new PersistenceException(ErrorCodes.PERSISTENCE_FAILED, 
    "Bulk insert failed", originalException);
```

### ❌ DON'T

```java
// Don't expose internal details
throw new RylliumException(ErrorCodes.INTERNAL_ERROR,
    "NullPointerException at line 42"); // ❌ Exposes implementation

// Don't use wrong error codes
throw new UploadException(ErrorCodes.JOB_NOT_FOUND, ...); // ❌ Wrong category

// Don't swallow exceptions
catch (Exception e) {
    throw new RylliumException(ErrorCodes.INTERNAL_ERROR, "Error"); // ❌ Lost context
}

// Don't log sensitive data
log.error("Failed for user {} with password {}", user, password); // ❌ NEVER
```

### Security Considerations

- **Never expose stack traces** in API responses
- **Never include credentials** in error messages or logs  
- **Sanitize user input** before including in error messages
- **Use generic messages** for security-sensitive failures (auth, permissions)

---

## Troubleshooting

### Finding Errors in Logs

Every error includes a `traceId`. Search logs:

```bash
# Find all related log entries
grep "a1b2c3d4" /var/log/ryllium/*.log

# Or in aggregated logs
kubectl logs -l app=api-gateway | grep "a1b2c3d4"
```

### Common Issues

**Q: Error response has `INTERNAL_ERROR` but I expected specific code**

A: Check that:
1. Your exception extends `RylliumException`
2. Handler for your exception type exists in `GlobalExceptionHandler`
3. Handler is annotated with `@ExceptionHandler`

**Q: TraceId is null**

A: Ensure you're using `generateTraceId()` from `BaseExceptionHandler`

**Q: HTTP status doesn't match expected**

A: Check `ErrorCodes` enum - the status is determined by the enum value, not the exception class

---

## FAQ

### Q: Why not use Spring's `@ResponseStatus`?

The same exception type can need different HTTP codes. `UploadException` might be 400 (bad request) or 404 (not found) depending on the `ErrorCode`.

### Q: Why immutable `ErrorResponse` record?

Records are immutable by default, preventing accidental modification. The builder pattern allows flexible construction.

### Q: Why 8-char traceId instead of full UUID?

Balance between uniqueness and usability. 8 chars is enough for short-term correlation, easy to copy/paste, and fits in log fields.

### Q: Can I add handler in controller instead of GlobalExceptionHandler?

Yes, but avoid it. Controller-level handlers take precedence, which can cause inconsistent error formats.

### Q: How do validation errors get formatted?

`@Valid` errors are handled automatically by `handleValidationException()`, which extracts field-level errors into the `details` array:

```json
{
  "errorCode": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "details": [
    "fileName: must not be blank",
    "chunkSize: must be greater than 0"
  ]
}
```

---

## Quick Reference

### Exception Hierarchy

```
RylliumException (base)
├── UploadException (api-gateway)
├── BatchJobException (batch-processor)
├── PersistenceException (data-persister)
├── ServiceCommunicationException (all)
├── ResourceNotFoundException (all)
└── ValidationException (all)
```

### Package Locations

| Component | Package |
|-----------|---------|
| ErrorCodes | `com.example.ryllium.common.dto` |
| ErrorResponse | `com.example.ryllium.common.dto` |
| RylliumException | `com.example.ryllium.common.exception` |
| BaseExceptionHandler | `com.example.ryllium.common.exception` |
| Domain exceptions | `com.example.ryllium.common.exception` |
| Service handlers | `com.example.ryllium.{module}.config` |

### Need Help?

- **Questions?** Post in `#ryllium-dev` Slack channel
- **Found a bug?** Create issue with `exception-handling` label
- **Proposing changes?** Discuss in team sync first (affects all services)

---

*This document is maintained by the Platform Team. For updates, edit `docs/EXCEPTION_HANDLING.md` and notify all teams.*

