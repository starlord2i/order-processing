#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

echo "==> Checking Docker..."
if ! docker info >/dev/null 2>&1; then
  echo "ERROR: Docker is not running."
  echo "Start Docker Desktop, wait until it is ready, then re-run this script."
  exit 1
fi

echo "==> Starting Kafka + Kafka UI..."
docker compose up -d

echo "==> Waiting for Kafka UI on http://localhost:8090 ..."
for i in $(seq 1 60); do
  if curl -sf http://localhost:8090 >/dev/null 2>&1; then
    echo "Kafka UI is up: http://localhost:8090"
    docker compose ps
    exit 0
  fi
  sleep 2
done

echo "ERROR: Kafka UI did not become ready in time."
echo "--- docker compose ps ---"
docker compose ps || true
echo "--- kafka-ui logs ---"
docker compose logs --tail=80 kafka-ui || true
exit 1
