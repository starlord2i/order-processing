#!/usr/bin/env bash
set -euo pipefail

cd /workspace

if ! getent group docker >/dev/null 2>&1; then
  sudo groupadd docker
fi
if ! id -nG "$USER" | grep -qw docker; then
  sudo usermod -aG docker "$USER" 2>/dev/null || true
fi

if ! sudo docker info >/dev/null 2>&1; then
  sudo dockerd >/tmp/dockerd.log 2>&1 &
  for _ in $(seq 1 30); do
    if sudo docker info >/dev/null 2>&1; then
      break
    fi
    sleep 1
  done
fi

sudo docker info >/dev/null

if sudo docker compose ps -a 2>/dev/null | grep -q order-kafka; then
  if ! sudo docker inspect --format='{{.State.Health.Status}}' order-kafka 2>/dev/null | grep -q healthy; then
    sudo docker compose down -v
  fi
fi

sudo docker compose up -d

for _ in $(seq 1 60); do
  if sudo docker compose ps --status running 2>/dev/null | grep -q order-kafka; then
    if sudo docker inspect --format='{{.State.Health.Status}}' order-kafka 2>/dev/null | grep -q healthy; then
      exit 0
    fi
  fi
  sleep 2
done

echo "Kafka did not become healthy in time" >&2
sudo docker compose ps
sudo docker logs order-kafka 2>&1 | tail -30
exit 1
