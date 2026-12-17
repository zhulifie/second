#!/usr/bin/env bash
# 本地启动两个后端。密钥只从 .env.local（或已导出的环境变量）读取，不内置任何默认密钥；
# 必填变量缺失时直接报错退出，不会带弱配置启动。
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/java" ]]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi
command -v java >/dev/null 2>&1 || { echo "未找到 java，请设置 JAVA_HOME（JDK 8）或把 java 加入 PATH" >&2; exit 1; }

if [[ -f .env.local ]]; then
  set -a; # shellcheck disable=SC1091
  source .env.local; set +a
elif [[ -f .env ]]; then
  set -a; # shellcheck disable=SC1091
  source .env; set +a
fi

missing=()
for var in DB_USERNAME DB_PASSWORD REDIS_PASSWORD JWT_SECRET SERVICE_TOKEN DB_AES_KEY_BASE64; do
  if [[ -z "${!var:-}" ]]; then missing+=("$var"); fi
done
if [[ "${CRYPTO_ENABLED:-false}" == "true" ]]; then
  for var in RSA_PRIVATE_KEY RSA_PUBLIC_KEY; do
    if [[ -z "${!var:-}" ]]; then missing+=("$var"); fi
  done
fi
if [[ "${SSL_ENABLED:-false}" == "true" ]]; then
  for var in SSL_KEYSTORE SSL_KEYSTORE_PASSWORD; do
    if [[ -z "${!var:-}" ]]; then missing+=("$var"); fi
  done
fi
if (( ${#missing[@]} > 0 )); then
  echo "缺少必填环境变量：${missing[*]}" >&2
  echo "本地开发请先运行 ./scripts/gen-dev-keys.sh 生成 .env.local；生产请通过密钥管理注入。" >&2
  exit 1
fi

export CRYPTO_ENABLED="${CRYPTO_ENABLED:-false}"
export SSL_ENABLED="${SSL_ENABLED:-false}"
export KAFKA_ENABLED="${KAFKA_ENABLED:-false}"
# 本地默认 dev profile（开启 Swagger）；生产部署不要用本脚本，须显式 SPRING_PROFILES_ACTIVE=prod
export SPRING_PROFILES_ACTIVE="${SPRING_PROFILES_ACTIVE:-dev}"

for jar in user-service/target/user-service-1.0.0.jar admin-service/target/admin-service-1.0.0.jar; do
  if [[ ! -f "$ROOT/$jar" ]]; then
    echo "未找到 $jar，请先 mvn -DskipTests package" >&2
    exit 1
  fi
done

mkdir -p "$ROOT/data/export" "$ROOT/logs"
nohup java -jar "$ROOT/user-service/target/user-service-1.0.0.jar" > "$ROOT/logs/user-service.log" 2>&1 &
echo $! > "$ROOT/logs/user-service.pid"
nohup java -jar "$ROOT/admin-service/target/admin-service-1.0.0.jar" > "$ROOT/logs/admin-service.log" 2>&1 &
echo $! > "$ROOT/logs/admin-service.pid"
echo "started user=$(cat "$ROOT/logs/user-service.pid") admin=$(cat "$ROOT/logs/admin-service.pid") profile=$SPRING_PROFILES_ACTIVE"
