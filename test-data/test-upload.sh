#!/bin/bash
# Test script to upload a CSV file to Ryllium via API Gateway
# Usage: ./test-upload.sh [csv_file]

set -e

CSV_FILE="${1:-test-data/large-test.csv}"
API_URL="${API_URL:-http://localhost:8080}"
CHUNK_SIZE="${CHUNK_SIZE:-8388608}"  # 8MB default

if [ ! -f "$CSV_FILE" ]; then
    echo "Error: File not found: $CSV_FILE"
    exit 1
fi

FILE_SIZE=$(wc -c < "$CSV_FILE" | tr -d ' ')
FILENAME=$(basename "$CSV_FILE")

echo "=========================================="
echo "Ryllium Upload Test"
echo "=========================================="
echo "File: $CSV_FILE"
echo "Size: $FILE_SIZE bytes"
echo "API: $API_URL"
echo ""

# Step 1: Initialize upload
echo "Step 1: Initializing upload..."
INIT_RESPONSE=$(curl -s -X POST "$API_URL/api/upload/init" \
    -H "Content-Type: application/json" \
    -d "{\"filename\":\"$FILENAME\",\"totalBytes\":$FILE_SIZE,\"contentType\":\"text/csv\"}")

echo "Response: $INIT_RESPONSE"

UPLOAD_ID=$(echo "$INIT_RESPONSE" | grep -o '"uploadId":"[^"]*' | cut -d'"' -f4)
if [ -z "$UPLOAD_ID" ]; then
    echo "Error: Failed to get uploadId"
    exit 1
fi

echo "Upload ID: $UPLOAD_ID"
echo ""

# Step 2: Upload chunks
echo "Step 2: Uploading file..."
CHUNK_INDEX=0
OFFSET=0

while [ $OFFSET -lt $FILE_SIZE ]; do
    REMAINING=$((FILE_SIZE - OFFSET))
    CURRENT_CHUNK_SIZE=$((REMAINING < CHUNK_SIZE ? REMAINING : CHUNK_SIZE))

    echo "  Uploading chunk $CHUNK_INDEX (offset: $OFFSET, size: $CURRENT_CHUNK_SIZE)..."

    # Extract chunk and upload
    dd if="$CSV_FILE" bs=1 skip=$OFFSET count=$CURRENT_CHUNK_SIZE 2>/dev/null | \
        curl -s -X POST "$API_URL/api/upload/$UPLOAD_ID/chunk?chunkIndex=$CHUNK_INDEX" \
            -H "Content-Type: application/octet-stream" \
            --data-binary @-

    OFFSET=$((OFFSET + CURRENT_CHUNK_SIZE))
    CHUNK_INDEX=$((CHUNK_INDEX + 1))
done

echo "  Uploaded $CHUNK_INDEX chunk(s)"
echo ""

# Step 3: Finalize upload
echo "Step 3: Finalizing upload..."
FINALIZE_RESPONSE=$(curl -s -X POST "$API_URL/api/upload/$UPLOAD_ID/finalize?filename=$FILENAME&totalBytes=$FILE_SIZE")
echo "Response: $FINALIZE_RESPONSE"

JOB_ID=$(echo "$FINALIZE_RESPONSE" | grep -o '"jobId":"[^"]*' | cut -d'"' -f4)
echo "Job ID: $JOB_ID"
echo ""

# Step 4: Poll for status
echo "Step 4: Polling job status..."
while true; do
    STATUS_RESPONSE=$(curl -s "$API_URL/api/jobs/$JOB_ID/status")
    STATUS=$(echo "$STATUS_RESPONSE" | grep -o '"status":"[^"]*' | cut -d'"' -f4)
    PROGRESS=$(echo "$STATUS_RESPONSE" | grep -o '"progressPercent":[0-9]*' | cut -d':' -f2)

    echo "  Status: $STATUS ($PROGRESS%)"

    if [ "$STATUS" = "COMPLETED" ] || [ "$STATUS" = "FAILED" ] || [ "$STATUS" = "STOPPED" ]; then
        break
    fi

    sleep 2
done

echo ""
echo "=========================================="
echo "Final Status:"
echo "$STATUS_RESPONSE" | python3 -m json.tool 2>/dev/null || echo "$STATUS_RESPONSE"
echo "=========================================="

