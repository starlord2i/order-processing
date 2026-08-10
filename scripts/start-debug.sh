#!/usr/bin/env bash
# Start the Spring Boot app with JDWP so an IDE can attach on :5005
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

PROFILE="${SPRING_PROFILES_ACTIVE:-embedded}"
DEBUG_PORT="${DEBUG_PORT:-5005}"
FAIL_RATE="${DOWNSTREAM_FAILURE_RATE:-0}"

echo "==> Debug listen port: ${DEBUG_PORT}"
echo "==> Spring profile: ${PROFILE}"
echo "==> Attach your IDE with: Attach to Remote Debug (localhost:5005)"
echo "==> Then POST http://localhost:8080/api/orders to hit breakpoints"
echo

export DOWNSTREAM_FAILURE_RATE="${FAIL_RATE}"
exec ./mvnw spring-boot:run \
  -Dspring-boot.run.profiles="${PROFILE}" \
  -Dspring-boot.run.jvmArguments="-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:${DEBUG_PORT}"
