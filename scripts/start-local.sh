#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
export JAVA_HOME="${JAVA_HOME:-/workspace/run-check/tools/jdk8u514-b01}"
export PATH="$JAVA_HOME/bin:$PATH"
if [[ -f .env ]]; then set -a; source .env; set +a; fi
export DB_AES_KEY_BASE64="${DB_AES_KEY_BASE64:-r6N4J1Nb9TW5mFxhA6fUUg==}"
export JWT_SECRET="${JWT_SECRET:-dev-only-change-me-please-32bytes-min}"
export SERVICE_TOKEN="${SERVICE_TOKEN:-dev-service-token-change-me}"
export CRYPTO_ENABLED="${CRYPTO_ENABLED:-false}"
export SSL_ENABLED="${SSL_ENABLED:-false}"
export KAFKA_ENABLED="${KAFKA_ENABLED:-false}"
mkdir -p "$ROOT/data/export" "$ROOT/logs"
nohup java -jar "$ROOT/user-service/target/user-service-1.0.0.jar" > "$ROOT/logs/user-service.log" 2>&1 &
echo $! > "$ROOT/logs/user-service.pid"
nohup java -jar "$ROOT/admin-service/target/admin-service-1.0.0.jar" > "$ROOT/logs/admin-service.log" 2>&1 &
echo $! > "$ROOT/logs/admin-service.pid"
echo "started user=$(cat "$ROOT/logs/user-service.pid") admin=$(cat "$ROOT/logs/admin-service.pid")"
