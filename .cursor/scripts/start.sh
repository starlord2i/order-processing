#!/usr/bin/env bash
set -euo pipefail

cd /workspace

if ! docker info >/dev/null 2>&1; then
  sudo dockerd >/tmp/dockerd.log 2>&1 &
  for _ in $(seq 1 30); do
    if docker info >/dev/null 2>&1; then
      break
    fi
    sleep 1
  done
fi

docker info >/dev/null

docker compose up -d

for _ in $(seq 1 60); do
  if docker compose ps --status running 2>/dev/null | grep -q order-kafka; then
    if docker inspect --format='{{.State.Health.Status}}' order-kafka 2>/dev/null | grep -q healthy; then
      exit 0
    fi
  fi
  sleep 2
done

echo "Kafka did not become healthy in time" >&2
docker compose ps
docker logs order-kafka 2>&1 | tail -30
exit 1
