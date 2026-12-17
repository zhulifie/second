#!/usr/bin/env bash
# 生成本地开发随机密钥，写入被 .gitignore 忽略的 .env.local（权限 600）。
# 仓库内不内置任何可用开发密钥；生产环境请用部署平台的密钥管理注入，不要用本脚本的产物上生产。
set -euo pipefail
umask 077
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ENV_FILE="$ROOT/.env.local"

if [[ -f "$ENV_FILE" && "${1:-}" != "--force" ]]; then
  echo "已存在 $ENV_FILE，未覆盖。确需重新生成（将轮换全部本地密钥，已有数据库口令/加密数据会失效）请加 --force" >&2
  exit 1
fi

command -v openssl >/dev/null 2>&1 || { echo "需要 openssl" >&2; exit 1; }

rand_b64() { openssl rand -base64 "$1" | tr -d '\n'; }

# RSA 密钥对（应用层出入参加密用），PEM 换行转义为 \n 后单行写入 env
RSA_TMP="$(mktemp -d)"
trap 'rm -rf "$RSA_TMP"' EXIT
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$RSA_TMP/private.pem" 2>/dev/null
openssl rsa -pubout -in "$RSA_TMP/private.pem" -out "$RSA_TMP/public.pem" 2>/dev/null
pem_one_line() { awk '{printf "%s\\n", $0}' "$1"; }

cat > "$ENV_FILE" <<EOF
# 本地开发环境变量（scripts/gen-dev-keys.sh 随机生成，勿提交、勿用于生产）
DB_USERNAME=scaffold_app
DB_PASSWORD=$(rand_b64 24)
MYSQL_ROOT_PASSWORD=$(rand_b64 24)
USER_DB_URL=jdbc:mysql://127.0.0.1:3306/admin_user?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
ADMIN_DB_URL=jdbc:mysql://127.0.0.1:3306/admin_biz?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
REDIS_HOST=127.0.0.1
REDIS_PORT=6379
REDIS_PASSWORD=$(rand_b64 24)
JWT_SECRET=$(rand_b64 48)
SERVICE_TOKEN=$(rand_b64 32)
DB_AES_KEY_BASE64=$(rand_b64 16)
BOOTSTRAP_ADMIN_USERNAME=admin
BOOTSTRAP_ADMIN_PASSWORD=$(rand_b64 18)
CRYPTO_ENABLED=false
RSA_PRIVATE_KEY="$(pem_one_line "$RSA_TMP/private.pem")"
RSA_PUBLIC_KEY="$(pem_one_line "$RSA_TMP/public.pem")"
SSL_ENABLED=false
CORS_ALLOWED_ORIGINS=http://127.0.0.1:5173,http://localhost:5173
KAFKA_ENABLED=false
KAFKA_BOOTSTRAP=127.0.0.1:9092
USER_SERVER_PORT=8081
ADMIN_SERVER_PORT=8082
USER_SERVICE_BASE_URL=http://127.0.0.1:8081
SPRING_PROFILES_ACTIVE=dev
EOF
chmod 600 "$ENV_FILE"

echo "本地随机密钥已写入 $ENV_FILE（权限 600，已被 .gitignore 忽略）"
echo "下一步："
echo "  docker compose --env-file .env.local up -d"
echo "  mvn -DskipTests package && ./scripts/start-local.sh"
echo "引导管理员用户名/初始口令见 .env.local 的 BOOTSTRAP_ADMIN_USERNAME / BOOTSTRAP_ADMIN_PASSWORD，首次登录后须改密。"
