#!/usr/bin/env python3
"""Generate large CSV files for testing Ryllium chunked uploads."""

import csv
import random
import sys
from datetime import datetime, timedelta

def generate_csv(output_file: str, num_rows: int):
    """Generate a CSV file with random transaction data."""

    first_names = ["Alice", "Bob", "Charlie", "Diana", "Eve", "Frank", "Grace", "Henry", "Ivy", "Jack",
                   "Kate", "Leo", "Mia", "Noah", "Olivia", "Peter", "Quinn", "Rose", "Sam", "Tina"]
    last_names = ["Smith", "Johnson", "Williams", "Brown", "Jones", "Miller", "Davis", "Garcia",
                  "Rodriguez", "Wilson", "Martinez", "Anderson", "Taylor", "Thomas", "Moore"]
    cities = ["NewYork", "LosAngeles", "Chicago", "Houston", "Phoenix", "Philadelphia", "SanAntonio",
              "SanDiego", "Dallas", "SanJose", "Austin", "Jacksonville", "FortWorth", "Columbus", "Charlotte"]
    states = ["NY", "CA", "IL", "TX", "AZ", "PA", "FL", "OH", "NC", "IN", "WA", "CO", "MA", "VA", "NJ"]
    statuses = ["PENDING", "COMPLETED", "FAILED", "REFUNDED"]
    categories = ["Electronics", "Clothing", "Food", "Services", "Other"]

    print(f"Generating {num_rows:,} rows to {output_file}...")

    with open(output_file, 'w', newline='') as f:
        writer = csv.writer(f)

        # Header
        writer.writerow([
            "id", "firstName", "lastName", "email", "phone", "address",
            "city", "state", "zipCode", "country", "amount", "currency",
            "transactionDate", "status", "category"
        ])

        # Data rows
        base_date = datetime(2026, 1, 1)
        for i in range(1, num_rows + 1):
            first = random.choice(first_names)
            last = random.choice(last_names)
            city = random.choice(cities)
            state = random.choice(states)

            row = [
                i,
                first,
                last,
                f"{first.lower()}.{last.lower()}{i}@example.com",
                f"+1-555-{random.randint(100,999):03d}-{random.randint(1000,9999):04d}",
                f"{random.randint(1, 9999)} Main Street Apt {random.randint(1, 100)}",
                city,
                state,
                f"{random.randint(10000, 99999):05d}",
                "USA",
                f"{random.randint(1, 9999)}.{random.randint(0, 99):02d}",
                "USD",
                (base_date + timedelta(days=random.randint(0, 365))).strftime("%Y-%m-%d"),
                random.choice(statuses),
                random.choice(categories)
            ]
            writer.writerow(row)

            if i % 10000 == 0:
                print(f"  Generated {i:,} rows...")

    # Get file size
    import os
    size_bytes = os.path.getsize(output_file)
    if size_bytes >= 1024 * 1024:
        size_str = f"{size_bytes / (1024*1024):.2f} MB"
    elif size_bytes >= 1024:
        size_str = f"{size_bytes / 1024:.2f} KB"
    else:
        size_str = f"{size_bytes} bytes"

    print(f"\nDone!")
    print(f"File: {output_file}")
    print(f"Size: {size_str} ({size_bytes:,} bytes)")
    print(f"Rows: {num_rows:,}")

if __name__ == "__main__":
    output = sys.argv[1] if len(sys.argv) > 1 else "test-data/large-test.csv"
    rows = int(sys.argv[2]) if len(sys.argv) > 2 else 100000
    generate_csv(output, rows)

