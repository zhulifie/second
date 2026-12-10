# 企业级后台管理脚手架（DDD 四层，第一版）

两个后端微服务 + 公共模块 + Vue3 前端。后端按 DDD 四层拆分：`interfaces`、`application`、`domain`、`infrastructure`。

- `common`：统一返回、分页 DTO、异常码、加解密、日志脱敏、traceId、纵表服务、OkHttp 封装
- `user-service`：用户 / 角色 / 权限 / 登录 JWT+Redis / 登录锁定 / 操作审计 / 敏感字段入库加密
- `admin-service`：员工业务、异步 Excel 导出、纵表示例；远程调用 user-service 鉴权
- `web`：Vue 3 + Vite + Element Plus

技术：Java 8、Spring Boot 2.7.18、MyBatis-Plus、MySQL 8、Redis、Kafka（可选）、Flyway、springdoc。


## DDD 四层

`user-service` 和 `admin-service` 各自按四层分包，依赖只向内：接口层调用应用层，应用层调用领域层；基础设施层实现领域层定义的接口，领域层不依赖外层。

| 层 | 包 | 放什么 |
|----|----|--------|
| 接口层 | `interfaces` | REST 接口、入参出参 DTO、过滤器、权限切面 |
| 应用层 | `application` | 应用服务、导出事件 `ExportRequestedEvent`、`@Async` 监听器 |
| 领域层 | `domain` | 领域对象、仓储接口、三个导出公共方法 |
| 基础设施层 | `infrastructure` | MyBatis-Plus、Excel 写出、本地文件、远程调用 user-service、Kafka |

`common` 不单独做业务，放两个服务共用的能力：统一返回、分页 DTO、异常码、加解密、日志脱敏、traceId、纵表、OkHttp。

包路径：

- 用户服务：`com.enterprise.scaffold.user.interfaces` / `application` / `domain` / `infrastructure`
- 后台业务服务：`com.enterprise.scaffold.admin.interfaces` / `application` / `domain` / `infrastructure`

## 一、本机准备

1. JDK 8（编译目标 class major 52）
2. Maven 3.8+
3. Node.js 18+（前端）
4. MySQL 8 或 MariaDB、Redis
5. （可选）Docker / Docker Compose：一键起 MySQL、Redis、Kafka
6. （可选）OpenSSL：生成 HTTPS 证书与开发密钥

创建库（不用 Docker 时手工执行）：

```bash
mysql -uroot -proot -e "CREATE DATABASE IF NOT EXISTS admin_user DEFAULT CHARACTER SET utf8mb4; CREATE DATABASE IF NOT EXISTS admin_biz DEFAULT CHARACTER SET utf8mb4;"
```

复制环境变量：

```bash
cd /path/to/admin-scaffold
cp .env.example .env
# 按需要修改 JWT_SECRET、SERVICE_TOKEN、DB_AES_KEY_BASE64
set -a; source .env; set +a
```

生成开发密钥（可选）：

```bash
./scripts/gen-dev-keys.sh
```

## 二、用 Docker Compose 起依赖（有 Docker 时）

```bash
docker compose up -d
docker compose ps
```

会启动：

- MySQL `127.0.0.1:3306`（root/root，自动建 `admin_user`、`admin_biz`）
- Redis `127.0.0.1:6379`
- Kafka KRaft `127.0.0.1:9092`

没有 Docker 时，本机自己装 MySQL/MariaDB 和 Redis 即可。Kafka 默认关闭（`KAFKA_ENABLED=false`），不影响启动。

## 三、HTTPS 证书（可选）

默认 `SSL_ENABLED=false`，HTTP 即可联调。要开 HTTPS：

```bash
./scripts/gen-certs.sh
export SSL_ENABLED=true
export SSL_KEYSTORE=classpath:keystore.p12
export SSL_KEYSTORE_PASSWORD=changeit
export SSL_KEY_ALIAS=scaffold
```

信任自签名证书：

```bash
# Linux 示例
sudo cp certs/scaffold.crt /usr/local/share/ca-certificates/scaffold.crt
sudo update-ca-certificates
```

浏览器也可手动导入 `certs/scaffold.crt`。  
**不要把生产私钥提交进仓库**；`certs/*.p12`、`*.key` 已在 `.gitignore`。

开 HTTPS 后：

- user-service：`https://127.0.0.1:8081`
- admin-service：`https://127.0.0.1:8082`
- 前端 `vite.config.js` 代理 target 改成 https，并视情况关闭证书校验（仅开发）

## 四、编译与测试

```bash
export JAVA_HOME=/path/to/jdk8
export PATH="$JAVA_HOME/bin:$PATH"
export DB_AES_KEY_BASE64='你的Base64AES密钥'   # TypeHandler / 单测不强制，启动写敏感字段时需要

mvn test
mvn -DskipTests package
```

确认 class 版本：

```bash
javap -verbose common/target/classes/com/enterprise/scaffold/common/api/ApiResponse.class | grep "major version"
# 应为 52
```

## 五、启动两个后端

```bash
set -a; source .env; set +a
export DB_AES_KEY_BASE64
export SERVICE_TOKEN
export JWT_SECRET

# 终端 1
java -jar user-service/target/user-service-1.0.0.jar

# 终端 2
java -jar admin-service/target/admin-service-1.0.0.jar
```

健康检查：

```bash
curl -s http://127.0.0.1:8081/actuator/health
curl -s http://127.0.0.1:8082/actuator/health
```

Swagger：

- http://127.0.0.1:8081/swagger-ui.html
- http://127.0.0.1:8082/swagger-ui.html

Flyway 会在首次启动时自动建表并写入种子数据。

## 六、初始账号

| 用户名 | 密码 | 说明 |
|--------|------|------|
| admin | Admin@123 | 超级管理员，全部权限 |
| zhangsan | User@123 | 普通用户，仅 `user:view`，用于水平越权演示 |

## 七、接口联调（出入参加密默认关闭）

默认 `CRYPTO_ENABLED=false`，方便 curl。需要加密时设为 `true`，并配置 RSA PEM。

### 1. 登录

```bash
curl -s -X POST http://127.0.0.1:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -H 'X-Trace-Id: demo-trace-001' \
  -d '{"username":"admin","password":"Admin@123"}'
```

记下返回的 `data.token` 和 `traceId`。

### 2. 用户分页

```bash
TOKEN=刚才的token
curl -s "http://127.0.0.1:8081/api/users?pageNo=1&pageSize=10" \
  -H "Authorization: Bearer $TOKEN" \
  -H 'X-Trace-Id: demo-trace-001'
```

### 3. 垂直越权（用 zhangsan 调用户列表）

先登录 zhangsan，再用其 token 调 `/api/users`，应返回 `code=40300`。

### 4. 水平越权

用 zhangsan 的 token 访问 admin 的用户详情：

```bash
# 假设 admin 的 id=1，zhangsan 的 id=2
curl -s http://127.0.0.1:8081/api/users/1 \
  -H "Authorization: Bearer $ZHANGSAN_TOKEN"
# 期望 code=40301
```

访问自己的 `/api/users/2` 应成功。

### 5. 登录锁定

连续用错误密码登录同一用户名 5 次，第 6 次起返回 `40101`（锁定 600 秒，可配置）。

### 6. 跨服务鉴权 + 员工导出

```bash
# admin-service 会带 X-Service-Token 调 user-service /internal/auth/current
curl -s -X POST http://127.0.0.1:8082/api/employees/exports \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -H 'X-Trace-Id: demo-trace-001' \
  -d '{}'

# 查进度
curl -s http://127.0.0.1:8082/api/exports/{taskId} \
  -H "Authorization: Bearer $TOKEN" \
  -H 'X-Trace-Id: demo-trace-001'

# 下载
curl -L -o employees.xlsx \
  http://127.0.0.1:8082/api/exports/{taskId}/download \
  -H "Authorization: Bearer $TOKEN"
```

在两个服务日志里搜同一个 `traceId=`，可串起跨服务调用。

### 7. 纵表（超长备注）

```bash
# 写入超长备注（按 scaffold.vertical.segment-length 切段）
curl -s -X PUT http://127.0.0.1:8082/api/employees/1/remark \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"remark":"'"$(python3 - <<'PY'
print('测'*300)
PY
)"'"}'

curl -s http://127.0.0.1:8082/api/employees/1 \
  -H "Authorization: Bearer $TOKEN"
```

库表 `admin_biz.sys_vertical_field` 可看到多段记录。

## 八、出入参加密与防重放

1. `CRYPTO_ENABLED=true`
2. 配置 `RSA_PRIVATE_KEY` / `RSA_PUBLIC_KEY`（PEM，换行可用 `\n`）
3. 前端设 `VITE_CRYPTO_ENABLED=true`
4. 请求头：
   - `X-AES-Key`：RSA-OAEP(SHA-256) 加密后的 AES 密钥（Base64）
   - `X-Timestamp`：秒级时间戳
   - `X-Nonce`：一次性随机串（Redis 去重）
5. 请求/响应 JSON body：`{"payload":"<AES-GCM Base64>"}`  
内部调用或排查可加 `X-Skip-Crypto: true`（仅建议开发环境）。

## 九、前端

```bash
cd web
npm install
npm run build
npm run dev
```

打开 http://127.0.0.1:5173  

页面：登录、用户管理、角色权限、员工异步导出。  
菜单/按钮按权限码显示；路由无权限会回到登录页。  
开发代理：`/user-api` → 8081，`/admin-api` → 8082。

## 十、能力对照（便于找代码）

| 能力 | 关键类 / 路径 |
|------|----------------|
| 统一返回 / 异常码 | `common/.../api/ApiResponse` `ErrorCode` `GlobalExceptionHandler` |
| 公共分页 | `PageRequest` `PageResponse` |
| JWT + Redis 登录态 | `user/.../JwtTokenService` `TokenStore` `/api/auth/login` `/api/auth/logout` |
| 登录锁定 | `LoginLockService` |
| RBAC / 垂直越权 | `@RequirePermission` `PermissionAspect` |
| 水平越权 | `UserApplicationService#getById/updateProfile` |
| 敏感日志脱敏 | `SensitiveDataConverter` + `logback-spring.xml` 的 `%sensitiveMsg` |
| 出入参加密 / 防重放 | `RequestCryptoFilter` |
| 库内敏感字段加密 | `DbAesTypeHandler`（`sys_user.mobile/email`） |
| 服务间凭证 | 请求头 `X-Service-Token`；`/internal/auth/current` |
| Trace | `TraceFilter` `TraceContext`，响应与日志带 `traceId` |
| 异步导出（三种场景，见第十三节） | `StreamingExcelExporter`（单 sheet）`MultiSheetStreamingExcelExporter`（多 sheet）`StatisticsReportExcelExporter`（统计报表）；`/api/employees/exports` `/api/employees/exports/status-sheets` `/api/employees/exports/department-report` `/api/exports/{id}` |
| 纵表 | `VerticalFieldService` `/api/employees/{id}/remark` |
| 操作审计 | `sys_audit_log` / `AuditLogRepository` |
| Kafka 示例 | `admin/.../KafkaDemoConfig`（`KAFKA_ENABLED=true`） |
| HTTP 封装 | `common/.../http/OkHttpSupport` |

## 十一、目录结构

```
admin-scaffold/
  pom.xml
  common/
  user-service/
  admin-service/
  web/
  docker-compose.yml
  deploy/mysql-init/
  scripts/gen-certs.sh
  scripts/gen-dev-keys.sh
  certs/                 # 本地生成，勿提交私钥
  .env.example
  README.md
```

## 十二、说明

- Kafka、HTTPS、出入参加密均可按环境变量开关。
- 导出任务状态在内存中；重启 admin-service 后进行中的任务会丢失。

## 十三、异步导出的三个公共方法（按场景分开）

不同场景各用一个公共方法，不融合成一个方法。
三种导出场景各有一个公共方法，每个方法的分页循环都写在自己的方法里，三个方法之间不互相调用，也没有再抽一个三方共用的分页循环。

| 场景 | 公共方法 | 提交入口 | 导出编码 |
|------|----------|----------|----------|
| 单 sheet 明细导出 | `domain/export/StreamingExcelExporter#execute(taskId, PagedExportHandler, query, pageSize)` | `POST /api/employees/exports` | `company-employee` |
| 多 sheet 导出 | `domain/export/MultiSheetStreamingExcelExporter#execute(taskId, MultiSheetExportDefinition, query, pageSize)` | `POST /api/employees/exports/status-sheets` | `company-employee-status-sheets` |
| 统计报表导出（SQL 有 GROUP BY / SUM / COUNT） | `domain/export/StatisticsReportExcelExporter#execute(taskId, StatisticsReportExportHandler, query, pageSize)` | `POST /api/employees/exports/department-report` | `department-statistics-report` |

三个提交入口都要求权限 `export:employee`（没有新增权限码，不改种子数据）。
进度和下载都用原来的接口：`GET /api/exports/{taskId}`、`GET /api/exports/{taskId}/download`。

### 调用方怎么选

异步方式不变：提交时用 `ApplicationEventPublisher` 发布 `ExportRequestedEvent`，监听方法是 `@Async("exportTaskExecutor")`，跑在自建线程池上（带 `MdcTaskDecorator`，异步线程日志仍有 traceId）。

`ExportRequestedListener#onExportRequested` 按导出编码查 `ExportDefinitionRegistry#sceneOf(code)` 得到场景，再调用对应的公共方法：

```java
ExportScene scene = definitionRegistry.sceneOf(event.getExportCode());
switch (scene) {
    case MULTI_SHEET:
        multiSheetStreamingExcelExporter.execute(...);   // 多 sheet
        break;
    case STATISTICS_REPORT:
        statisticsReportExcelExporter.execute(...);      // 统计报表
        break;
    case SINGLE_SHEET:
    default:
        streamingExcelExporter.execute(...);             // 单 sheet 明细
        break;
}
```

这里只是分发。新增一种导出时：
- 单 sheet 明细：实现 `PagedExportHandler`（照 `EmployeePagedExportHandler`）。
- 多 sheet：实现 `MultiSheetExportDefinition`，里面列出若干个 `ExportSheet`，每个 sheet 有自己的 sheet 名、行类型、`count`、`fetchPage`（照 `EmployeeStatusMultiSheetExportDefinition`）。
- 统计报表：实现 `StatisticsReportExportHandler`（照 `DepartmentStatisticsReportHandler`）。

三种场景的导出编码不能重复，启动时 `ExportDefinitionRegistry` 会检查。

### 多 sheet 导出的步骤

打开一个工作簿，先把每个 sheet 的总条数查出来，合计作为进度的分母。然后按 sheet 列表逐个处理，对每个 sheet：

1. 查这个 sheet 的总条数；
2. 算总页数：总条数为 0 时是 0，否则 `(总条数 + 每页条数 - 1) / 每页条数`；
3. 从第 1 页到总页数，逐页查询、写入当前 sheet、丢掉这一页。

没有数据的 sheet 仍然会出现在文件里，并带表头。

xlsx 单个 sheet 最多 1,048,576 行（含表头），所以数据行上限是 1,048,575。某个 sheet 的数据超过上限时，接着写到下一个 sheet，名称是「原名_2」「原名_3」。上限可配置：

```yaml
export:
  sheet-max-data-rows: 1048575   # 环境变量 EXPORT_SHEET_MAX_DATA_ROWS
```

同一个工作簿里不同 sheet 可以有不同的行类型：多 sheet 用 `MultiSheetExcelWorkbookFactory`，工作簿级别不绑定行类型，`startSheet(sheetNo, sheetName, rowType)` 时按 sheet 设置表头。单 sheet 路径继续用原来的 `ExcelDocumentWriterFactory`，没有改。

示例「在职员工」「离职员工」：每个 sheet 固定自己的在职状态，提交参数里的姓名、部门、职位、性别会同时作用到两个 sheet；提交参数里的 status 会被 sheet 自己的状态覆盖。

### 统计报表导出的 SQL 写法

分页的单位是分组之后的一行（例如一个部门一行），不是原始明细。不要先查出全部明细再在内存里分组。

总数：用手写子查询统计分组后的行数，不用 MyBatis-Plus 分页插件对 GROUP BY 自动生成的 count（可能算成明细行数）：

```sql
SELECT COUNT(*) FROM (
    SELECT department
    FROM company_employee
    WHERE status = 1          -- 可选过滤条件
    GROUP BY department
) t
```

分页：在 GROUP BY 之后排序，排序字段必须能唯一确定一组，再 LIMIT：

```sql
SELECT department, COUNT(*) AS employee_count, SUM(salary) AS salary_sum
FROM company_employee
WHERE status = 1
GROUP BY department
ORDER BY department
LIMIT offset, pageSize
```

代码位置：`infrastructure/persistence/mapper/DepartmentStatisticsMapper`。分页那一页关掉插件自带的 count，和员工导出一致：

```java
Page<DepartmentStatisticsDO> page = new Page<>(pageNo, pageSize, false);
mapper.selectDepartmentGroupPage(page, query);
```

`StatisticsReportExcelExporter` 里：分组后行数为 0 时总页数是 0（仍写表头），否则 `(分组后行数 + 每页条数 - 1) / 每页条数`，从第 1 页到总页数逐页写入。

### 联调

```bash
# 多 sheet
curl -s -X POST http://127.0.0.1:8082/api/employees/exports/status-sheets \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H 'X-Trace-Id: demo-multi-001' -d '{}'

# 统计报表
curl -s -X POST http://127.0.0.1:8082/api/employees/exports/department-report \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H 'X-Trace-Id: demo-stats-001' -d '{}'

# 进度、下载和单 sheet 一样
curl -s http://127.0.0.1:8082/api/exports/{taskId} -H "Authorization: Bearer $TOKEN"
curl -L -o out.xlsx http://127.0.0.1:8082/api/exports/{taskId}/download -H "Authorization: Bearer $TOKEN"
```
