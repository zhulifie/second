#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CERT_DIR="$ROOT/certs"
mkdir -p "$CERT_DIR"
# AES-128 key
openssl rand -base64 16 > "$CERT_DIR/db-aes.key.b64"
# RSA for request crypto if not exists
if [[ ! -f "$CERT_DIR/dev-rsa-private.pem" ]]; then
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$CERT_DIR/dev-rsa-private.pem"
  openssl rsa -pubout -in "$CERT_DIR/dev-rsa-private.pem" -out "$CERT_DIR/dev-rsa-public.pem"
fi
openssl rand -base64 32 > "$CERT_DIR/jwt.secret.b64"
openssl rand -base64 24 > "$CERT_DIR/service.token.b64"
echo "密钥已写入 $CERT_DIR ，请复制到 .env，不要提交真实生产密钥"
