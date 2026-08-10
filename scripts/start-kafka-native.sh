#!/usr/bin/env bash
# Start Apache Kafka locally in KRaft mode (no Docker / no virtualization required).
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
KAFKA_VERSION="${KAFKA_VERSION:-3.7.2}"
SCALA_VERSION="${SCALA_VERSION:-2.13}"
DIST_NAME="kafka_${SCALA_VERSION}-${KAFKA_VERSION}"
INSTALL_DIR="${ROOT_DIR}/.kafka/${DIST_NAME}"
DOWNLOAD_URL="https://archive.apache.org/dist/kafka/${KAFKA_VERSION}/${DIST_NAME}.tgz"
DATA_DIR="${ROOT_DIR}/.kafka/data"
PID_FILE="${ROOT_DIR}/.kafka/kafka.pid"
LOG_FILE="${ROOT_DIR}/.kafka/kafka.log"
PROP_FILE="${ROOT_DIR}/.kafka/server.properties"

if ! command -v java >/dev/null 2>&1; then
  echo "ERROR: Java is required. Install JDK 17+ and ensure 'java' is on PATH."
  exit 1
fi

mkdir -p "${ROOT_DIR}/.kafka"

if [[ ! -d "${INSTALL_DIR}" ]]; then
  echo "==> Downloading Apache Kafka ${KAFKA_VERSION} (one-time)..."
  curl -fL --retry 3 -o "${ROOT_DIR}/.kafka/${DIST_NAME}.tgz" "${DOWNLOAD_URL}"
  tar -xzf "${ROOT_DIR}/.kafka/${DIST_NAME}.tgz" -C "${ROOT_DIR}/.kafka"
  rm -f "${ROOT_DIR}/.kafka/${DIST_NAME}.tgz"
fi

if [[ -f "${PID_FILE}" ]] && kill -0 "$(cat "${PID_FILE}")" 2>/dev/null; then
  echo "Kafka already running (pid $(cat "${PID_FILE}")). Bootstrap: localhost:9092"
  exit 0
fi

# Prefer localhost advertised listener for local app development
cp "${INSTALL_DIR}/config/kraft/server.properties" "${PROP_FILE}"
# Ensure listeners advertise localhost for host processes
if grep -q '^advertised.listeners=' "${PROP_FILE}"; then
  sed -i.bak 's|^advertised.listeners=.*|advertised.listeners=PLAINTEXT://localhost:9092|' "${PROP_FILE}"
else
  echo 'advertised.listeners=PLAINTEXT://localhost:9092' >> "${PROP_FILE}"
fi
# Keep log dirs under the project .kafka folder
sed -i.bak "s|^log.dirs=.*|log.dirs=${DATA_DIR}|" "${PROP_FILE}"
rm -f "${PROP_FILE}.bak"

if [[ ! -d "${DATA_DIR}" ]]; then
  echo "==> Formatting KRaft storage..."
  CLUSTER_ID="$("${INSTALL_DIR}/bin/kafka-storage.sh" random-uuid)"
  "${INSTALL_DIR}/bin/kafka-storage.sh" format -t "${CLUSTER_ID}" -c "${PROP_FILE}"
fi

echo "==> Starting Kafka on localhost:9092 ..."
nohup "${INSTALL_DIR}/bin/kafka-server-start.sh" "${PROP_FILE}" >"${LOG_FILE}" 2>&1 &
echo $! > "${PID_FILE}"

for i in $(seq 1 45); do
  if "${INSTALL_DIR}/bin/kafka-topics.sh" --bootstrap-server localhost:9092 --list >/dev/null 2>&1; then
    echo "Kafka is ready at localhost:9092"
    echo "Logs: ${LOG_FILE}"
    echo "Stop with: ./scripts/stop-kafka-native.sh"
    echo
    echo "Watch messages (instead of Kafka UI):"
    echo "  ${INSTALL_DIR}/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic order-events --from-beginning"
    exit 0
  fi
  sleep 1
done

echo "ERROR: Kafka did not become ready. See ${LOG_FILE}"
exit 1
