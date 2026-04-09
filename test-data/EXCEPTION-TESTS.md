# Exception Trigger Test Files - Quick Reference

## Usage
```bash
cd test-data
./test-exception.sh exception-triggers/<file>
```

## Available Test Files

| File | Exception | Error Code |
|------|-----------|------------|
| **CSV Parse Errors** |||
| `csv-parse-error--unclosed-quote.csv` | BatchJobException | CSV_PARSE_ERROR |
| `csv-parse-error--mismatched-columns.csv` | BatchJobException | CSV_PARSE_ERROR |
| `csv-parse-error--binary-garbage.csv` | BatchJobException | CSV_PARSE_ERROR |
| `csv-parse-error--null-bytes.csv` | BatchJobException | CSV_PARSE_ERROR |
| **Validation Errors** |||
| `validation-error--empty-required-fields.csv` | ValidationException | DATA_VALIDATION_FAILED |
| `validation-error--invalid-email-format.csv` | ValidationException | DATA_VALIDATION_FAILED |
| `validation-error--invalid-amount-format.csv` | ValidationException | DATA_VALIDATION_FAILED |
| `validation-error--invalid-date-format.csv` | ValidationException | DATA_VALIDATION_FAILED |
| **Persistence Errors** |||
| `duplicate-record--same-id-twice.csv` | PersistenceException | DUPLICATE_RECORD |
| **Upload Errors** |||
| `file-too-large--oversized.csv` (55MB) | UploadException | FILE_TOO_LARGE |
| **Format Errors** |||
| `unsupported-format--actually-json.csv` | BatchJobException | UNSUPPORTED_FILE_FORMAT |
| `unsupported-format--actually-xml.csv` | BatchJobException | UNSUPPORTED_FILE_FORMAT |

## Example Output
```json
{
  "errorCode": "CSV_PARSE_ERROR",
  "message": "CSV parse error at line 3: Unclosed quote",
  "path": "/api/batch/finalize/abc123",
  "timestamp": "2026-04-10T10:30:00Z",
  "traceId": "a1b2c3d4"
}
```

See `exception-triggers/README.md` for full documentation.

