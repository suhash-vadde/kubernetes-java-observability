#!/usr/bin/env bash
# Generate synthetic demo traffic so dashboards/alerts have something to show.
# This is NOT a load test and produces no performance claims.
set -u
BASE_URL="${BASE_URL:-http://localhost:8080}"
ROUNDS="${ROUNDS:-60}"

for i in $(seq 1 "$ROUNDS"); do
  curl -s -o /dev/null -X POST "$BASE_URL/api/orders" \
    -H 'Content-Type: application/json' \
    -d "{\"customerId\":\"cust-$((i % 5))\",\"sku\":\"SKU-$((i % 7))\",\"quantity\":1,\"amount\":19.99}"
  # Every 10th request: out-of-stock rejection (409, business metric, warn log)
  if [ $((i % 10)) -eq 0 ]; then
    curl -s -o /dev/null -X POST "$BASE_URL/api/orders" \
      -H 'Content-Type: application/json' \
      -d '{"customerId":"cust-1","sku":"OUT-OF-STOCK","quantity":1,"amount":9.99}'
  fi
  # Every 15th: injected latency; every 20th: injected 500 (demo endpoints only)
  if [ $((i % 15)) -eq 0 ]; then curl -s -o /dev/null "$BASE_URL/api/demo/latency?ms=600"; fi
  if [ $((i % 20)) -eq 0 ]; then curl -s -o /dev/null "$BASE_URL/api/demo/error"; fi
  sleep 0.2
done
echo "Done. Open Grafana: http://localhost:3000 (admin/admin)"
