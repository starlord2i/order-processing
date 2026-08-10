#!/usr/bin/env bash
set -euo pipefail

cd /workspace
mvn -B dependency:go-offline
mvn -B package -DskipTests
