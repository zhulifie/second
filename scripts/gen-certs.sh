#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CERT_DIR="$ROOT/certs"
mkdir -p "$CERT_DIR"
cd "$CERT_DIR"

# 开发用自签名证书（不要把生成出的私钥当生产密钥提交）
openssl req -x509 -newkey rsa:2048 -sha256 -days 3650 -nodes \
  -keyout scaffold.key -out scaffold.crt \
  -subj "/CN=localhost" \
  -addext "subjectAltName=DNS:localhost,IP:127.0.0.1"

openssl pkcs12 -export -in scaffold.crt -inkey scaffold.key \
  -out scaffold.p12 -name scaffold -passout pass:changeit

# 复制到两个服务的 classpath 资源（本地开发）
cp scaffold.p12 "$ROOT/user-service/src/main/resources/keystore.p12"
cp scaffold.p12 "$ROOT/admin-service/src/main/resources/keystore.p12"

echo "已生成: $CERT_DIR/scaffold.p12"
echo "信任证书: sudo cp $CERT_DIR/scaffold.crt /usr/local/share/ca-certificates/scaffold.crt && sudo update-ca-certificates"
echo "或浏览器手动信任 $CERT_DIR/scaffold.crt"
