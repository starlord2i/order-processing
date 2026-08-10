#!/usr/bin/env bash
# Start Kafdrop (Kafka Web UI) without Docker on http://localhost:8090
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TOOLS_DIR="${ROOT_DIR}/.tools"
VERSION="${KAFDROP_VERSION:-4.2.0}"
JAR="${TOOLS_DIR}/kafdrop-${VERSION}.jar"
URL="https://github.com/obsidiandynamics/kafdrop/releases/download/${VERSION}/kafdrop-${VERSION}.jar"
PORT="${KAFDROP_PORT:-8090}"
BROKERS="${KAFKA_BOOTSTRAP_SERVERS:-localhost:9092}"

mkdir -p "${TOOLS_DIR}"

if [[ ! -f "${JAR}" ]]; then
  echo "==> Downloading Kafdrop ${VERSION}..."
  curl -fL --retry 3 -o "${JAR}" "${URL}"
fi

if ! curl -sf "${BROKERS/9092/}" >/dev/null 2>&1; then
  # best-effort broker check via kafka tools is optional; warn only
  echo "==> Starting Kafdrop against ${BROKERS} (ensure Kafka is already running)"
fi

echo "==> Kafdrop UI: http://localhost:${PORT}"
exec java --add-opens=java.base/sun.nio.ch=ALL-UNNAMED \
  -jar "${JAR}" \
  --server.port="${PORT}" \
  --kafka.brokerConnect="${BROKERS}"
