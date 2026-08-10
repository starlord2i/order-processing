#!/usr/bin/env bash
# Stop the native Kafka process started by start-kafka-native.sh
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PID_FILE="${ROOT_DIR}/.kafka/kafka.pid"
INSTALL_GLOB="${ROOT_DIR}/.kafka/kafka_*"

if [[ -f "${PID_FILE}" ]]; then
  PID="$(cat "${PID_FILE}")"
  if kill -0 "${PID}" 2>/dev/null; then
    echo "==> Stopping Kafka (pid ${PID})..."
    # Prefer graceful stop via kafka-server-stop if available
    STOP_SCRIPT="$(ls -d ${INSTALL_GLOB}/bin/kafka-server-stop.sh 2>/dev/null | head -1 || true)"
    if [[ -n "${STOP_SCRIPT}" ]]; then
      "${STOP_SCRIPT}" || true
    fi
    kill "${PID}" 2>/dev/null || true
    sleep 2
    kill -9 "${PID}" 2>/dev/null || true
  fi
  rm -f "${PID_FILE}"
  echo "Kafka stopped."
else
  echo "No Kafka pid file found (${PID_FILE}). Nothing to stop."
fi
