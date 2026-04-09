#!/bin/bash
#
# test-exception.sh - Upload a test file and display the error response
#
# Usage: ./test-exception.sh <csv-file>
# Example: ./test-exception.sh exception-triggers/csv-parse-error--unclosed-quote.csv
#

set -e

GATEWAY_URL="${GATEWAY_URL:-http://localhost:8080}"
FILE_PATH="${1:-exception-triggers/csv-parse-error--unclosed-quote.csv}"

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

echo -e "${BLUE}========================================${NC}"
echo -e "${BLUE}Exception Trigger Test${NC}"
echo -e "${BLUE}========================================${NC}"
echo -e "File: ${YELLOW}${FILE_PATH}${NC}"
echo ""

# Check if file exists
if [[ ! -f "$FILE_PATH" ]]; then
    echo -e "${RED}ERROR: File not found: $FILE_PATH${NC}"
    exit 1
fi

# Get file size
FILE_SIZE=$(ls -lh "$FILE_PATH" | awk '{print $5}')
echo -e "Size: ${YELLOW}${FILE_SIZE}${NC}"
echo ""

# Step 1: Initialize upload
echo -e "${GREEN}[1/3] Initializing upload...${NC}"
INIT_RESPONSE=$(curl -s -X POST "${GATEWAY_URL}/api/upload/init" \
    -H "Content-Type: application/json" \
    -d '{"fileName": "'"$(basename "$FILE_PATH")"'", "contentType": "text/csv"}')

echo "Response: $INIT_RESPONSE"

# Extract uploadId
UPLOAD_ID=$(echo "$INIT_RESPONSE" | grep -o '"uploadId":"[^"]*"' | cut -d'"' -f4)

if [[ -z "$UPLOAD_ID" ]]; then
    echo -e "${RED}Failed to get uploadId. Error response:${NC}"
    echo "$INIT_RESPONSE" | python3 -m json.tool 2>/dev/null || echo "$INIT_RESPONSE"
    exit 1
fi

echo -e "Upload ID: ${YELLOW}${UPLOAD_ID}${NC}"
echo ""

# Step 2: Upload file as single chunk
echo -e "${GREEN}[2/3] Uploading file content...${NC}"
CHUNK_RESPONSE=$(curl -s -w "\n%{http_code}" -X POST \
    "${GATEWAY_URL}/api/upload/${UPLOAD_ID}/chunk?chunkIndex=0" \
    -H "Content-Type: application/octet-stream" \
    --data-binary @"$FILE_PATH")

HTTP_CODE=$(echo "$CHUNK_RESPONSE" | tail -n1)
CHUNK_BODY=$(echo "$CHUNK_RESPONSE" | sed '$d')

echo "HTTP Status: $HTTP_CODE"
if [[ "$HTTP_CODE" != "200" && "$HTTP_CODE" != "202" ]]; then
    echo -e "${RED}Chunk upload failed:${NC}"
    echo "$CHUNK_BODY" | python3 -m json.tool 2>/dev/null || echo "$CHUNK_BODY"
    exit 0  # This might be the expected error
fi
echo ""

# Step 3: Finalize upload (this triggers processing)
echo -e "${GREEN}[3/3] Finalizing upload (triggers batch processing)...${NC}"
FINALIZE_RESPONSE=$(curl -s -w "\n%{http_code}" -X POST \
    "${GATEWAY_URL}/api/upload/${UPLOAD_ID}/finalize")

HTTP_CODE=$(echo "$FINALIZE_RESPONSE" | tail -n1)
FINALIZE_BODY=$(echo "$FINALIZE_RESPONSE" | sed '$d')

echo "HTTP Status: $HTTP_CODE"
echo ""

# Pretty print the response
echo -e "${BLUE}========================================${NC}"
if [[ "$HTTP_CODE" =~ ^[45] ]]; then
    echo -e "${RED}ERROR RESPONSE:${NC}"
else
    echo -e "${GREEN}SUCCESS RESPONSE:${NC}"
fi
echo -e "${BLUE}========================================${NC}"

echo "$FINALIZE_BODY" | python3 -m json.tool 2>/dev/null || echo "$FINALIZE_BODY"

echo ""
echo -e "${BLUE}========================================${NC}"

# Extract traceId if present
TRACE_ID=$(echo "$FINALIZE_BODY" | grep -o '"traceId":"[^"]*"' | cut -d'"' -f4)
if [[ -n "$TRACE_ID" ]]; then
    echo -e "Trace ID: ${YELLOW}${TRACE_ID}${NC}"
    echo -e "Search logs: ${BLUE}grep '$TRACE_ID' logs/*.log${NC}"
fi

