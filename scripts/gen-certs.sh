#!/usr/bin/env bash
# 生成本地开发用自签名证书（certs/ 已被 .gitignore 忽略）。
# keystore 口令随机生成并写入 .env.local，不使用任何固定口令；生产须用正式 CA 证书。
set -euo pipefail
umask 077
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CERT_DIR="$ROOT/certs"
ENV_FILE="$ROOT/.env.local"
mkdir -p "$CERT_DIR"
cd "$CERT_DIR"

command -v openssl >/dev/null 2>&1 || { echo "需要 openssl" >&2; exit 1; }

openssl req -x509 -newkey rsa:2048 -sha256 -days 3650 -nodes \
  -keyout scaffold.key -out scaffold.crt \
  -subj "/CN=localhost" \
  -addext "subjectAltName=DNS:localhost,IP:127.0.0.1" 2>/dev/null

KEYSTORE_PASSWORD="$(openssl rand -base64 24 | tr -d '\n')"
openssl pkcs12 -export -in scaffold.crt -inkey scaffold.key \
  -out scaffold.p12 -name scaffold -passout "pass:$KEYSTORE_PASSWORD"
chmod 600 scaffold.key scaffold.p12

# 把 SSL 配置写入 .env.local（更新已有行或追加），口令不打印到终端
touch "$ENV_FILE"
chmod 600 "$ENV_FILE"
set_env() {
  local key="$1" value="$2"
  if grep -q "^${key}=" "$ENV_FILE"; then
    # 用临时文件替换，避免 sed 转义口令中的特殊字符
    awk -v k="$key" -v v="$value" 'BEGIN{FS=OFS="="} $1==k{$0=k"="v} {print}' "$ENV_FILE" > "$ENV_FILE.tmp"
    mv "$ENV_FILE.tmp" "$ENV_FILE"
  else
    printf '%s=%s\n' "$key" "$value" >> "$ENV_FILE"
  fi
  chmod 600 "$ENV_FILE"
}
set_env SSL_ENABLED true
set_env SSL_KEYSTORE "file:$CERT_DIR/scaffold.p12"
set_env SSL_KEYSTORE_PASSWORD "$KEYSTORE_PASSWORD"
set_env SSL_KEY_ALIAS scaffold

echo "已生成: $CERT_DIR/scaffold.p12（自签名，仅本地开发）"
echo "SSL_ENABLED/SSL_KEYSTORE/SSL_KEYSTORE_PASSWORD/SSL_KEY_ALIAS 已写入 $ENV_FILE"
echo "信任证书: sudo cp $CERT_DIR/scaffold.crt /usr/local/share/ca-certificates/scaffold.crt && sudo update-ca-certificates"
echo "或浏览器手动信任 $CERT_DIR/scaffold.crt"
