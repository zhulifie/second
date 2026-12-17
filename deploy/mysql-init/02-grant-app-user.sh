#!/usr/bin/env bash
# MySQL 镜像只会把 MYSQL_USER 授权到 MYSQL_DATABASE（admin_user）；
# 这里补上业务库 admin_biz 的授权，使两服务共用同一非 root 业务账号。
# 仅在数据目录首次初始化时执行；已有数据卷的环境需手工执行等价 GRANT（见 README）。
set -euo pipefail

: "${MYSQL_USER:?MYSQL_USER 未设置}"
: "${MYSQL_PASSWORD:?MYSQL_PASSWORD 未设置}"

escape_sql() {
  # 转义单引号与反斜杠，避免口令中的特殊字符破坏 SQL
  printf '%s' "$1" | sed -e 's/\\/\\\\/g' -e "s/'/\\\\'/g"
}

APP_USER_ESC="$(escape_sql "$MYSQL_USER")"
APP_PASSWORD_ESC="$(escape_sql "$MYSQL_PASSWORD")"

mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" <<SQL
CREATE DATABASE IF NOT EXISTS admin_biz DEFAULT CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS '${APP_USER_ESC}'@'%' IDENTIFIED BY '${APP_PASSWORD_ESC}';
GRANT ALL PRIVILEGES ON admin_user.* TO '${APP_USER_ESC}'@'%';
GRANT ALL PRIVILEGES ON admin_biz.* TO '${APP_USER_ESC}'@'%';
FLUSH PRIVILEGES;
SQL
