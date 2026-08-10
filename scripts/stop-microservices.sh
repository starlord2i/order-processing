#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

for module in order-service order-processor-service payment-inventory-service; do
  pid_file=".run-logs/${module}.pid"
  if [[ -f "${pid_file}" ]]; then
    pid="$(cat "${pid_file}")"
    echo "Stopping ${module} (pid ${pid})..."
    kill "${pid}" 2>/dev/null || true
    rm -f "${pid_file}"
  fi
done
echo "Done."
