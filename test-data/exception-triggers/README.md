# Exception Trigger Test Files

This directory contains test files designed to trigger specific exceptions in the Ryllium upload pipeline.
Use these files for manual testing of error handling behavior.

## How to Use

1. Start all services and MongoDB:
   ```bash
   docker compose up -d
   cd api-gateway && mvn spring-boot:run &
   cd batch-processor && mvn spring-boot:run &
   cd data-persister && mvn spring-boot:run &
   ```

2. Use the test script from the project root:
   ```bash
   cd test-data
   ./test-exception.sh exception-triggers/<filename>
   ```

   Example:
   ```bash
   ./test-exception.sh exception-triggers/csv-parse-error--unclosed-quote.csv
   ```

3. Observe the error response and check service logs for trace IDs.

---

## File Reference

### CSV Parse Errors (BatchJobException - CSV_PARSE_ERROR)

| File | Error Scenario |
|------|----------------|
| `csv-parse-error--unclosed-quote.csv` | Unclosed quoted field causes parser failure |
| `csv-parse-error--mismatched-columns.csv` | Rows with varying column counts |
| `csv-parse-error--binary-garbage.csv` | Binary data embedded in CSV |
| `csv-parse-error--null-bytes.csv` | NUL characters in data fields |

### Data Validation Errors (PersistenceException - DATA_VALIDATION_FAILED)

| File | Error Scenario |
|------|----------------|
| `validation-error--empty-required-fields.csv` | Required fields are empty |
| `validation-error--invalid-email-format.csv` | Malformed email addresses |
| `validation-error--invalid-amount-format.csv` | Non-numeric values in amount field |
| `validation-error--invalid-date-format.csv` | Unparseable date values |

### Duplicate Record Errors (PersistenceException - DUPLICATE_RECORD)

| File | Error Scenario |
|------|----------------|
| `duplicate-record--same-id-twice.csv` | Identical IDs in same batch |

### Upload Errors (UploadException)

| File | Error Scenario |
|------|----------------|
| `file-too-large--oversized.csv` | Exceeds max file size (configure limit first) |

### Format Errors (BatchJobException - UNSUPPORTED_FILE_FORMAT)

| File | Error Scenario |
|------|----------------|
| `unsupported-format--actually-json.csv` | JSON content with .csv extension |
| `unsupported-format--actually-xml.csv` | XML content with .csv extension |

---

## Expected Error Responses

Each file should produce an error response like:

```json
{
  "errorCode": "CSV_PARSE_ERROR",
  "message": "CSV parse error at line 3: Unclosed quote",
  "path": "/api/batch/finalize/abc123",
  "timestamp": "2026-04-10T10:30:00Z",
  "traceId": "a1b2c3d4"
}
```

Use the `traceId` to search logs across all services:
```bash
grep "a1b2c3d4" logs/*.log
```

---

## Adding New Test Files

When adding new exception triggers:
1. Use naming convention: `<error-category>--<specific-scenario>.csv`
2. Add entry to this README
3. Include minimal data to trigger the error (5-10 rows max)

