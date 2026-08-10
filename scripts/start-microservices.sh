#!/usr/bin/env bash
# Start all microservices locally (requires Kafka on :9092).
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

FAIL_RATE="${DOWNSTREAM_FAILURE_RATE:-0.2}"
KAFKA="${KAFKA_BOOTSTRAP_SERVERS:-localhost:9092}"

echo "==> Building modules..."
./mvnw -q -DskipTests package

mkdir -p .run-logs

start_one() {
  local module="$1"
  local jar
  jar="$(ls "${module}/target/${module}-"*.jar | head -1)"
  echo "==> Starting ${module} from ${jar}"
  nohup java -jar "${jar}" >".run-logs/${module}.log" 2>&1 &
  echo $! >".run-logs/${module}.pid"
}

export DOWNSTREAM_FAILURE_RATE="${FAIL_RATE}"
export KAFKA_BOOTSTRAP_SERVERS="${KAFKA}"
export PAYMENT_INVENTORY_BASE_URL="${PAYMENT_INVENTORY_BASE_URL:-http://localhost:8082}"

start_one payment-inventory-service
sleep 2
start_one order-processor-service
start_one order-service

echo
echo "Services starting:"
echo "  payment-inventory-service  http://localhost:8082"
echo "  order-processor-service    http://localhost:8081"
echo "  order-service              http://localhost:8080"
echo "Logs under .run-logs/  |  stop: ./scripts/stop-microservices.sh"
