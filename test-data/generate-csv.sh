#!/bin/bash
# Generate a large CSV file for testing chunked uploads
# Usage: ./generate-csv.sh [output_file] [num_rows]
# Example: ./generate-csv.sh large-test.csv 100000

OUTPUT_FILE="${1:-test-data/large-test.csv}"
NUM_ROWS="${2:-100000}"

echo "Generating $NUM_ROWS rows to $OUTPUT_FILE..."

# Header
echo "id,firstName,lastName,email,phone,address,city,state,zipCode,country,amount,currency,transactionDate,status,category" > "$OUTPUT_FILE"

# Data rows
for i in $(seq 1 $NUM_ROWS); do
    firstName="User$i"
    lastName="Lastname$((RANDOM % 1000))"
    email="user${i}@example.com"
    phone="+1-555-$(printf '%03d' $((RANDOM % 1000)))-$(printf '%04d' $((RANDOM % 10000)))"
    address="$((RANDOM % 9999)) Main Street Apt $((RANDOM % 100))"
    city="City$((RANDOM % 500))"
    state="ST"
    zipCode="$(printf '%05d' $((RANDOM % 100000)))"
    country="USA"
    amount="$((RANDOM % 10000)).$((RANDOM % 100))"
    currency="USD"
    transactionDate="2026-$(printf '%02d' $((RANDOM % 12 + 1)))-$(printf '%02d' $((RANDOM % 28 + 1)))"

    status=$((RANDOM % 4))
    case $status in
        0) status="PENDING" ;;
        1) status="COMPLETED" ;;
        2) status="FAILED" ;;
        3) status="REFUNDED" ;;
    esac

    category=$((RANDOM % 5))
    case $category in
        0) category="Electronics" ;;
        1) category="Clothing" ;;
        2) category="Food" ;;
        3) category="Services" ;;
        4) category="Other" ;;
    esac

    echo "$i,$firstName,$lastName,$email,$phone,\"$address\",$city,$state,$zipCode,$country,$amount,$currency,$transactionDate,$status,$category"
done >> "$OUTPUT_FILE"

FILE_SIZE=$(ls -lh "$OUTPUT_FILE" | awk '{print $5}')
BYTE_SIZE=$(wc -c < "$OUTPUT_FILE" | tr -d ' ')
echo ""
echo "Done!"
echo "File: $OUTPUT_FILE"
echo "Size: $FILE_SIZE ($BYTE_SIZE bytes)"
echo "Rows: $NUM_ROWS"

