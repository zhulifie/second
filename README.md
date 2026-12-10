# 企业级后台管理脚手架（DDD 四层，第二版）

两个后端微服务 + 公共模块 + Vue3 前端。后端按 DDD 四层拆分：`interfaces`、`application`、`domain`、`infrastructure`。

- `common`：统一返回、分页 DTO、异常码、加解密、日志脱敏、traceId、纵表服务、公共审批流 `ApprovalFlowService`、OkHttp 封装
- `user-service`：用户 / 角色 / 权限 / 登录 JWT+Redis / 登录锁定 / 操作审计 / 敏感字段入库加密
- `admin-service`：员工业务、异步 Excel 导出、纵表示例、审批流 HTTP 接口与本系统待办；远程调用 user-service 鉴权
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

`common` 不单独做业务，放两个服务共用的能力：统一返回、分页 DTO、异常码、加解密、日志脱敏、traceId、纵表、公共审批流、OkHttp。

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

页面：登录、用户管理、角色权限、员工异步导出、后台经办 `/handling`、后台经办详情 `/handling/:flowId`（见第十四节第 8 小节）、移动端待办 `/m/todos`、移动端审批 `/m/approvals/:flowId`（见第十四节第 7 小节）。  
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
| 公共审批流（第二版） | `ApprovalFlowService`；表 `approval_flow` / `approval_record` / `approval_todo`；接口见第十四节 |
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

## 十四、公共审批流（第二版）

审批能力放在 `common` 模块，Spring Bean 名：`ApprovalFlowService`（接口 + `ApprovalFlowServiceImpl`）。业务代码注入后调用；不要写成静态工具类。表只在业务库 `admin_biz`，由 admin-service Flyway `V2__approval.sql` 创建；未结束流程的唯一约束由 `V3__approval_open_unique.sql` 补充。移动端待办也在本系统（`approval_todo`），与后台共用同一套服务，没有第二套状态机。

### 1. 三张表

| 表 | 作用 | 关键字段 |
|----|------|----------|
| `approval_flow` | 一条业务单据一条流程实例 | `biz_type` `biz_id` `title` `applicant_id` `current_handler_id` `status` `version` |
| `approval_record` | 每一次操作一条流水 | `flow_id` `action` `operator_id` `from_user_id` `to_user_id` `opinion` |
| `approval_todo` | 本系统移动端待办 | `flow_id` `assignee_id` `title` `status` `finished_time` |

流程状态：`APPROVING` 审批中、`RETURNED` 已退回、`WITHDRAWN` 已撤回、`REJECTED` 已拒绝、`APPROVED` 已通过。

待办状态：

- `PENDING` 待处理
- `DONE` 当前处理人自己完成（审批通过、提交下一手、退回；发起人重新提交时关闭自己的退回待办）
- `CANCELLED` 连带关闭（撤回关闭未完成待办；拒绝时若仍有他人 PENDING 也会 CANCELLED）

### 2. 六个动作（必须按这个理解）

| 动作 | 谁可操作 | 前置状态 | 结果 |
|------|----------|----------|------|
| 提交 `SUBMIT` | 发起人；退回后也只能发起人再提 | 无未结束流程，或已有 `RETURNED` | 流程 `APPROVING`，当前处理人=第一手；给第一手建 `PENDING` 待办。若已有 `APPROVING` 则拒绝重复提交 |
| 撤回 `WITHDRAW` | 仅发起人 | 仅 `APPROVING` | 流程 `WITHDRAWN`；该流程所有 `PENDING` 待办 → `CANCELLED` |
| 审批 `APPROVE` | 仅当前处理人 | 仅 `APPROVING` | **同意并结束**，流程 `APPROVED`；当前人待办 → `DONE`；不建新待办 |
| 提交下一手 `SUBMIT_NEXT` | 仅当前处理人 | 仅 `APPROVING` | 必须指定下一个人；流程仍 `APPROVING`，当前处理人改为下一人；当前待办 → `DONE`，给下一人建 `PENDING` |
| 退回 `RETURN` | 仅当前处理人 | 仅 `APPROVING` | 退回**给发起人**；流程 `RETURNED`，当前处理人=发起人；当前待办 → `DONE`，给发起人建 `PENDING` |
| 拒绝 `REJECT` | 仅当前处理人 | 仅 `APPROVING` | 流程 `REJECTED`；当前人待办 → `DONE`，其余 `PENDING` → `CANCELLED` |

规则补充：

1. 同一 `biz_type + biz_id` 同一时刻不能有两条未结束流程（未结束 = `APPROVING` 或 `RETURNED`）。应用层 `submit` 会先查一次；数据库再用唯一索引兜底并发：`V3__approval_open_unique.sql` 在 `approval_flow` 上加两个 STORED 生成列 `open_biz_type`、`open_biz_id`（状态为 `APPROVING`/`RETURNED` 时等于 `biz_type`/`biz_id`，终态时为 NULL），并对这两列建唯一索引 `uk_approval_flow_open_biz`。唯一索引允许多个 NULL，所以同一单据可以有多条终态历史。两个请求同时提交同一单据时，后插入的一条会被该索引拦住，接口返回与应用层检查相同的业务冲突：`code=40900`，`message=该业务单据已有审批中的流程，不能重复提交`，不会把 SQL 异常抛给前端。若升级前库里已经有同一单据的多条未结束流程，V3 迁移会失败；先用下面的 SQL 查出来，人工确认保留哪一条，不要直接删数据：
   ```sql
   SELECT biz_type, biz_id, COUNT(*) c, GROUP_CONCAT(id) ids
   FROM approval_flow WHERE status IN ('APPROVING', 'RETURNED')
   GROUP BY biz_type, biz_id HAVING c > 1;
   ```
2. 终态（已通过 / 已拒绝 / 已撤回）后若业务要再发起，可再 `SUBMIT` 新建一条流程。
3. `approval_flow.version` 做乐观锁：两人同时处理时后提交的一方会收到冲突错误，提示刷新重试。
4. 操作人一律取登录上下文 `UserContext`（admin-service 的 `RemoteAuthFilter` 写入），服务内再校验发起人 / 当前处理人。

### 3. 代码位置

| 内容 | 路径 |
|------|------|
| 服务接口 / 实现 | `common/.../approval/ApprovalFlowService.java` `ApprovalFlowServiceImpl.java` |
| 表实体 / Mapper | `common/.../approval/*DO.java` `common/.../approval/mapper/*` |
| Bean 注册 | `common/.../config/CommonAutoConfiguration` |
| 业务库迁移 | `admin-service/src/main/resources/db/migration/V2__approval.sql`、`V3__approval_open_unique.sql` |
| 权限码迁移 | `user-service/src/main/resources/db/migration/V2__approval_permissions.sql` |
| HTTP | `admin-service/.../interfaces/rest/ApprovalController` |
| 应用层薄封装 | `admin-service/.../application/ApprovalApplicationService` |
| 单测 | `common/src/test/.../approval/ApprovalFlowServiceImplTest` |

权限码：`approval:submit`、`approval:operate`、`approval:todo`。超级管理员或 ADMIN 角色（V2 迁移后）可用。默认 `USER` 角色没有这些权限；要用 zhangsan 等普通账号做处理人，请在角色权限里勾选，或给该用户加 ADMIN。提交下一手需要第三个用户 id（库里默认只有 admin/zhangsan，可再建一个测试用户）。

### 4. 接口清单（admin-service，统一返回 `{ code, message, data, traceId }`）

先登录拿 token（与第七节相同），请求头带 `Authorization: Bearer <token>`。

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| POST | `/api/approvals/submit` | `approval:submit` | 提交 / 退回后重新提交 |
| POST | `/api/approvals/{flowId}/withdraw` | `approval:operate` 或 `approval:submit` | 撤回（仅发起人，仅审批中） |
| POST | `/api/approvals/{flowId}/approve` | `approval:operate` | 审批通过并结束 |
| POST | `/api/approvals/{flowId}/return` | `approval:operate` | 退回发起人 |
| POST | `/api/approvals/{flowId}/reject` | `approval:operate` | 拒绝 |
| POST | `/api/approvals/{flowId}/submit-next` | `approval:operate` | 提交下一手 |
| GET | `/api/approvals/{flowId}` | `approval:todo` | 流程详情（查看范围见下） |
| GET | `/api/approvals/by-biz?bizType=&bizId=` | `approval:todo` | 按业务单据查最新流程（查看范围见下） |
| GET | `/api/approvals/{flowId}/records` | `approval:todo` | 操作流水（查看范围见下） |
| GET | `/api/approvals/todos/mine?status=&pageNo=1&pageSize=10` | `approval:todo` | 当前用户待办（移动端） |

### 5. 照做联调（假设用户 id：发起人=1 admin，处理人 A=2，处理人 B=3）

准备：重启 user-service、admin-service，让 Flyway 跑完 V2。用两个账号登录（或超级管理员改库里的用户后分别登录）。下面用变量演示。

```bash
# 1) 登录发起人
TOKEN_APPLICANT=$(curl -s -X POST http://127.0.0.1:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"Admin@123"}' | jq -r '.data.token')

# 2) 提交：指定第一手处理人 firstHandlerId（换成真实用户 id）
curl -s -X POST http://127.0.0.1:8082/api/approvals/submit \
  -H "Authorization: Bearer $TOKEN_APPLICANT" \
  -H 'Content-Type: application/json' \
  -d '{"bizType":"LEAVE","bizId":"L-1001","title":"请假申请","firstHandlerId":2,"opinion":"请审批"}'
# 期望：status=APPROVING，currentHandlerId=2；库中 approval_todo 有一条 assignee_id=2、status=PENDING

# 3) 处理人登录后查待办
TOKEN_A=$(curl -s -X POST http://127.0.0.1:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"zhangsan","password":"User@123"}' | jq -r '.data.token')
curl -s "http://127.0.0.1:8082/api/approvals/todos/mine?status=PENDING&pageNo=1&pageSize=10" \
  -H "Authorization: Bearer $TOKEN_A"

# 4) 提交下一手（flowId 换成上一步返回的 id，nextHandlerId=3）
curl -s -X POST http://127.0.0.1:8082/api/approvals/1/submit-next \
  -H "Authorization: Bearer $TOKEN_A" \
  -H 'Content-Type: application/json' \
  -d '{"nextHandlerId":3,"opinion":"请 B 继续"}'
# 期望：仍 APPROVING，currentHandlerId=3；A 的待办 DONE，B 新增 PENDING

# 5) 审批通过并结束
curl -s -X POST http://127.0.0.1:8082/api/approvals/1/approve \
  -H "Authorization: Bearer $TOKEN_B" \
  -H 'Content-Type: application/json' \
  -d '{"opinion":"同意"}'
# 期望：APPROVED；当前待办 DONE；不再生成新待办

# 6) 退回给发起人（用另一张单据 L-1002，不要接着用第 5 步已通过的 L-1001）
# 先由发起人提交 L-1002，指定第一手处理人 2：
curl -s -X POST http://127.0.0.1:8082/api/approvals/submit \
  -H "Authorization: Bearer $TOKEN_APPLICANT" \
  -H 'Content-Type: application/json' \
  -d '{"bizType":"LEAVE","bizId":"L-1002","title":"请假申请-退回演示","firstHandlerId":2,"opinion":"请审批"}'
# 把下面的 {flowId} 换成这次返回的流程编号，再由当前处理人退回：
curl -s -X POST http://127.0.0.1:8082/api/approvals/{flowId}/return \
  -H "Authorization: Bearer $TOKEN_A" \
  -H 'Content-Type: application/json' \
  -d '{"opinion":"请补充材料"}'
# 期望：RETURNED，currentHandlerId=发起人；发起人多一条 PENDING

# 发起人改完再提交（同一 bizType+bizId）：
curl -s -X POST http://127.0.0.1:8082/api/approvals/submit \
  -H "Authorization: Bearer $TOKEN_APPLICANT" \
  -H 'Content-Type: application/json' \
  -d '{"bizType":"LEAVE","bizId":"L-1002","title":"请假申请-修订","firstHandlerId":2,"opinion":"已补充"}'
# 期望：同一 flowId，回到 APPROVING；发起人退回待办 DONE；第一手新 PENDING

# 7) 拒绝 / 撤回
curl -s -X POST http://127.0.0.1:8082/api/approvals/{flowId}/reject \
  -H "Authorization: Bearer $TOKEN_A" -H 'Content-Type: application/json' \
  -d '{"opinion":"不符合规定"}'
# 期望：REJECTED

curl -s -X POST http://127.0.0.1:8082/api/approvals/{flowId}/withdraw \
  -H "Authorization: Bearer $TOKEN_APPLICANT" -H 'Content-Type: application/json' \
  -d '{"opinion":"不请了"}'
# 期望：WITHDRAWN；PENDING 待办 CANCELLED
```

撤回与查看的权限补充：

- **撤回接口**：`POST /api/approvals/{flowId}/withdraw` 的接口权限是 `approval:operate` 或 `approval:submit`，有其中一个就能调（`PermissionAspect` 对注解里的多个权限码是「有其中一个就通过」）。所以只有提交权限的发起人也能撤回。服务内部仍然校验：**只有发起人**能撤回，而且**仅审批中**（`APPROVING`）。非发起人即使有 `approval:operate`，也会被服务拒绝（`code=40300`，`只有发起人可以执行该操作`）。
- **查看流程**（流程详情、按业务单据查最新流程、操作流水）：除了接口权限 `approval:todo`，还要求当前用户是这条流程的**发起人**、**当前处理人**，或在该流程的审批流水 `approval_record` 里出现过（`operator_id`、`from_user_id`、`to_user_id` 任一）。超级管理员可以看全部（与用户详情的水平越权例外一致）。其他人返回水平越权：`code=40301`，`message=无权查看该审批流程`。流程不存在时仍返回 `code=40400`。
- **我的待办** `GET /api/approvals/todos/mine` 始终只返回当前登录用户自己的待办，不变。

验证查看权限和撤回权限（接上面的变量；处理人 B 用第三个账号，例如用户 id=3）：

```bash
# 无关用户（例如新建的用户 id=4，角色里勾上 approval:todo）查看流程  → 期望 code=40301
curl -s "http://127.0.0.1:8082/api/approvals/{flowId}" -H "Authorization: Bearer $TOKEN_OUTSIDER"
curl -s "http://127.0.0.1:8082/api/approvals/{flowId}/records" -H "Authorization: Bearer $TOKEN_OUTSIDER"
curl -s "http://127.0.0.1:8082/api/approvals/by-biz?bizType=LEAVE&bizId=L-1001" -H "Authorization: Bearer $TOKEN_OUTSIDER"

# 发起人、当前处理人、流水里出现过的上一手处理人查看  → 期望 code=0
curl -s "http://127.0.0.1:8082/api/approvals/{flowId}" -H "Authorization: Bearer $TOKEN_APPLICANT"

# 只有 approval:submit 的发起人撤回自己审批中的流程  → 期望 code=0，status=WITHDRAWN
curl -s -X POST "http://127.0.0.1:8082/api/approvals/{flowId}/withdraw" \
  -H "Authorization: Bearer $TOKEN_APPLICANT" -H 'Content-Type: application/json' -d '{}'

# 非发起人（有 approval:operate）撤回别人的流程  → 期望 code=40300，只有发起人可以执行该操作
curl -s -X POST "http://127.0.0.1:8082/api/approvals/{flowId}/withdraw" \
  -H "Authorization: Bearer $TOKEN_A" -H 'Content-Type: application/json' -d '{}'

# 同一单据连续提交两次  → 第二次期望 code=40900，该业务单据已有审批中的流程，不能重复提交
```

业务代码注入示例：

```java
@Service
public class LeaveApplicationService {
    private final ApprovalFlowService approvalFlowService;

    public LeaveApplicationService(ApprovalFlowService approvalFlowService) {
        this.approvalFlowService = approvalFlowService;
    }

    public void submitLeave(String leaveId, Long firstHandlerId) {
        SubmitApprovalCommand cmd = new SubmitApprovalCommand();
        cmd.setBizType("LEAVE");
        cmd.setBizId(leaveId);
        cmd.setTitle("请假申请");
        cmd.setFirstHandlerId(firstHandlerId);
        approvalFlowService.submit(cmd);
    }
}
```

### 6. 单测

```bash
mvn -pl common -Dtest=ApprovalFlowServiceImplTest test
```

覆盖：提交生成待办、提交下一手换人、审批结束、退回给发起人、发起人再提交、拒绝、撤回，以及审批中重复提交、非当前处理人越权、查看流程的水平权限（发起人 / 当前处理人 / 流水参与人 / 超级管理员可看，无关用户 40301）、非发起人撤回被拒、插入时唯一索引冲突转成业务冲突。

### 7. 移动端待办列表页与审批页（前端）

前端 `web/` 里新增了两个手机宽度的页面，用单独的移动端布局（顶部一条深色标题栏，没有后台左侧 220px 侧栏；电脑浏览器打开时居中显示成 480px 宽的手机样式）。页面只调用第 4 小节已有的审批接口，审批后端规则没有改。

| 页面 | 地址 | 调用的接口 |
|------|------|-----------|
| 待办列表 | http://127.0.0.1:5173/m/todos | `GET /api/approvals/todos/mine?status=&pageNo=&pageSize=` |
| 审批页 | http://127.0.0.1:5173/m/approvals/{flowId} | `GET /api/approvals/{flowId}`、`GET /api/approvals/{flowId}/records`；按钮：`POST /api/approvals/{flowId}/approve`、`/return`、`/reject`、`/submit-next` |

- 待办列表：顶部四个筛选「全部 / 待处理 / 已处理 / 已取消」，默认选中「待处理」。每张卡片显示待办标题、待办状态、业务类型 / 业务单据、发起人、当前处理人、流程状态、收到时间。点卡片进入该流程的审批页。超过 10 条出现分页。
- 审批页：显示标题、流程状态、流程编号、业务类型、业务单据、发起人、当前处理人、发起 / 更新时间，下面是操作流水（动作、操作人、流转到谁、意见、时间）。
- 底部四个按钮「审批 / 退回 / 拒绝 / 提交下一手」只在**当前登录人是当前处理人，且流程是审批中，且有 `approval:operate` 权限**时显示。否则不显示按钮，只显示一行原因（例如「你不是当前处理人，只能查看」「流程当前为「已通过」，不能再操作」）。
- 点按钮会弹出确认框，可以填意见（选填）。「提交下一手」的确认框要另外填**下一个人的用户 ID**。页面上没有「重新提交」和「撤回」按钮。
- 人员只显示用户 ID（例如「用户 2（我）」），因为审批接口只返回用户 id，没有返回姓名。

#### 7.1 权限

- 打开这两个页面、查待办和详情需要 `approval:todo`。
- 点审批 / 退回 / 拒绝 / 提交下一手需要 `approval:operate`。
- 前端按登录时返回的权限判断：左侧菜单「移动端待办」只有有 `approval:todo` 的人才显示；没有 `approval:todo` 的人直接输入 `/m/todos` 会被送回登录页。
- V2 迁移默认只把三个审批权限给了 `ADMIN` 角色。普通角色要在角色里加上。前端「角色权限」页只能查看，不能勾选，用下面两种方式之一：

方式一：SQL（把权限补给 `USER` 角色，已经有的不会重复插）

```bash
mysql -uroot -proot -e "
INSERT INTO admin_user.sys_role_permission(role_id, permission_id)
SELECT r.id, p.id FROM admin_user.sys_role r CROSS JOIN admin_user.sys_permission p
WHERE r.role_code = 'USER' AND p.perm_code IN ('approval:todo','approval:operate','approval:submit')
  AND NOT EXISTS (SELECT 1 FROM admin_user.sys_role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);"
```

方式二：接口（注意这个接口会**替换**该角色的全部权限，要先查出现有的再一起传）

```bash
TOKEN=$(curl -s -X POST http://127.0.0.1:8081/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"Admin@123"}' | jq -r '.data.token')
curl -s http://127.0.0.1:8081/api/roles -H "Authorization: Bearer $TOKEN"              # 看角色 id，USER 一般是 2
curl -s http://127.0.0.1:8081/api/roles/permissions -H "Authorization: Bearer $TOKEN"  # 看权限 id，approval:submit=12、approval:operate=13、approval:todo=14
curl -s -X PUT http://127.0.0.1:8081/api/roles/2/permissions -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"permissionIds":[4,12,13,14]}'   # 4 是 USER 原有的 user:view
```

改完权限后，相关账号要**退出重新登录**，前端才会拿到新权限。

#### 7.2 照做：从造一条待办到在手机页面处理

1. 启动两个后端（第五节）和前端：

   ```bash
   cd web
   npm install   # 第一次
   npm run dev
   ```

2. 造一条给处理人的待办。注意：第一手处理人不能是发起人自己，所以让 zhangsan（用户 2）发起，第一手指定 admin（用户 1）。

   ```bash
   TOKEN_ZS=$(curl -s -X POST http://127.0.0.1:8081/api/auth/login -H 'Content-Type: application/json' \
     -d '{"username":"zhangsan","password":"User@123"}' | jq -r '.data.token')
   curl -s -X POST http://127.0.0.1:8082/api/approvals/submit -H "Authorization: Bearer $TOKEN_ZS" \
     -H 'Content-Type: application/json' \
     -d '{"bizType":"EXPENSE","bizId":"E-MOBILE-001","title":"报销申请：移动端演示","firstHandlerId":1,"opinion":"请审批"}'
   ```

   返回 `data.status=APPROVING`、`data.currentHandlerId=1`，记住 `data.id`（流程编号）。如果返回「该业务单据已有审批中的流程」，把 `bizId` 换一个再提。

3. 浏览器打开 http://127.0.0.1:5173/m/todos ，用 **admin / Admin@123** 登录。登录后自动回到待办列表。「待处理」里能看到「报销申请：移动端演示」。也可以先登录后台，点左侧菜单「移动端待办」。
   用手机看：默认 `npm run dev` 只监听 127.0.0.1，手机访问不到。先停掉前端，改用 `npm run dev -- --host 0.0.0.0` 启动，再用电脑的局域网 IP 打开 `http://<电脑局域网IP>:5173/m/todos`（前提是手机和运行前端、后端的机器网络互通）。在电脑上也可以用 Chrome 开发者工具（F12）切到手机模式查看。

4. 点这张卡片，进入审批页。确认显示标题、业务单据 `EXPENSE / E-MOBILE-001`、发起人「用户 2」、当前处理人「用户 1（我）」、状态「审批中」，底部有四个按钮。

5. 任选一个按钮试：
   - **审批**：弹框可填意见 → 确定。流程变为「已通过」，按钮消失。
   - **退回**：弹框可填意见 → 确定。流程变为「已退回」，退给发起人 zhangsan，zhangsan 的待办里多一条待处理。
   - **拒绝**：弹框可填意见 → 确定。流程变为「已拒绝」，按钮消失。
   - **提交下一手**：填下一个人的用户 ID（例如 lisi 是 3）和意见 → 确定。流程仍「审批中」，当前处理人变成用户 3，admin 的按钮消失；用 lisi / User@123 登录 http://127.0.0.1:5173/m/todos 能看到这条待办并继续处理。填自己的 id 会被提示「下一手处理人不能是自己」。

6. 回到待办列表，切到「已处理」能看到刚处理完的那条。

账号：admin / Admin@123（用户 1）、zhangsan / User@123（用户 2）、lisi / User@123（用户 3）。

#### 7.3 前端代码位置

| 内容 | 路径 |
|------|------|
| 移动端布局（顶部栏、返回、退出） | `web/src/layouts/MobileLayout.vue` |
| 待办列表页 | `web/src/views/mobile/MobileTodos.vue` |
| 审批页 | `web/src/views/mobile/MobileApproval.vue` |
| 状态中文与颜色 | `web/src/views/mobile/labels.js` |
| 审批接口封装（走 `/admin-api` → 8082） | `web/src/api/approval.js` |
| 当前用户 id、权限判断 | `web/src/utils/auth.js` |
| 路由 `/m/todos`、`/m/approvals/:flowId` | `web/src/router/index.js` |

### 8. 后台经办页面（桌面布局，前端）

在后台桌面布局（左侧 220px 侧栏的 `MainLayout`）里新增「经办」页面，不是移动端那套无侧栏的布局。页面只调用第 4 小节已有的审批接口，和移动端待办共用同一套后端，审批后端规则没有改。

| 页面 | 地址 | 调用的接口 |
|------|------|-----------|
| 经办列表 | http://127.0.0.1:5173/handling | `GET /api/approvals/todos/mine?status=&pageNo=&pageSize=` |
| 经办详情 | http://127.0.0.1:5173/handling/{flowId} | `GET /api/approvals/{flowId}`、`GET /api/approvals/{flowId}/records`；按钮：`POST /api/approvals/{flowId}/approve`、`/return`、`/reject`、`/submit-next` |

- 左侧菜单：在「员工导出」下面、「移动端待办」上面新增「经办」，只有有 `approval:todo` 的人才显示。打开经办详情时左侧仍高亮「经办」。没有 `approval:todo` 的人直接输入 `/handling` 会被送回登录页。
- 经办列表：当前登录用户的待办，表格展示。顶部筛选「全部 / 待处理 / 已处理 / 已取消」，默认选中「待处理」。列：标题、待办状态、业务类型、业务单据、发起人、当前处理人、流程状态、收到时间、操作（「经办」）。点一行或点「经办」进入经办详情。每页 10 条。
- 经办详情，从上到下：
  1. 顶部：「返回经办列表」按钮和标题「经办详情」。
  2. **经办信息**：标题、流程编号、流程状态、业务类型、业务单据、发起人、当前处理人、发起时间、更新时间。
  3. **经办操作**：四个按钮「审批 / 退回 / 拒绝 / 提交下一手」，只在**当前登录人是当前处理人，且流程是审批中，且有 `approval:operate` 权限**时显示。否则不显示按钮，只显示一行原因（例如「当前处理人是用户 3，你不是当前处理人，只能查看。」「流程当前为「已退回」，不能再操作。」）。点按钮弹出确认框，意见选填；「提交下一手」要另外填下一个人的用户 ID，填自己的 id 会提示「下一手处理人不能是自己」。页面上没有「重新提交」和「撤回」按钮。
  4. **页面最下面「审批流信息」**：这条流程的操作流水，按时间先后排列。上面一条流转条，例如「发起人：用户 2 → 提交给 用户 1 → 提交下一手给 用户 3 → 待用户 3处理」；下面一张表：序号、时间、动作（提交 / 撤回 / 审批 / 退回 / 拒绝 / 提交下一手）、操作人、流转到、意见。
- 人员只显示用户 ID（例如「用户 2（我）」），因为审批接口只返回用户 id，没有返回姓名。

#### 8.1 照做：打开后台经办页面

1. 启动两个后端（第五节）和前端：

   ```bash
   cd web
   npm install   # 第一次
   npm run dev
   ```

2. 造一条给 admin 处理的待办（第一手处理人不能是发起人自己，所以让 zhangsan（用户 2）发起，第一手指定 admin（用户 1））：

   ```bash
   TOKEN_ZS=$(curl -s -X POST http://127.0.0.1:8081/api/auth/login -H 'Content-Type: application/json' \
     -d '{"username":"zhangsan","password":"User@123"}' | jq -r '.data.token')
   curl -s -X POST http://127.0.0.1:8082/api/approvals/submit -H "Authorization: Bearer $TOKEN_ZS" \
     -H 'Content-Type: application/json' \
     -d '{"bizType":"EXPENSE","bizId":"E-HANDLING-001","title":"报销申请：后台经办演示","firstHandlerId":1,"opinion":"请审批"}'
   ```

   记住返回的 `data.id`（流程编号）。如果返回「该业务单据已有审批中的流程」，把 `bizId` 换一个再提。

3. 浏览器打开 http://127.0.0.1:5173/login ，用 **admin / Admin@123** 登录，点左侧菜单「经办」，或者直接打开 http://127.0.0.1:5173/handling 。「待处理」里能看到「报销申请：后台经办演示」。

4. 点这一行，进入经办详情 `/handling/{flowId}`。确认：
   - 上面「经办信息」显示标题、业务单据 `EXPENSE / E-HANDLING-001`、发起人「用户 2」、当前处理人「用户 1（我）」、状态「审批中」。
   - 「经办信息」下面有「经办操作：审批 / 退回 / 拒绝 / 提交下一手」四个按钮。
   - 页面最下面「审批流信息」有一条「提交」记录，操作人用户 2，流转到用户 1（我）。

5. 任选一个按钮试，效果和移动端一样：
   - **审批**：流程变为「已通过」，按钮消失，审批流信息多一条「审批」。
   - **退回**：流程变为「已退回」，退给发起人 zhangsan，审批流信息多一条「退回」。
   - **拒绝**：流程变为「已拒绝」，按钮消失，审批流信息多一条「拒绝」。
   - **提交下一手**：填下一个人的用户 ID（例如 lisi 是 3）→ 确定。流程仍「审批中」，当前处理人变成用户 3，admin 的按钮消失，审批流信息多一条「提交下一手」。

6. 点「返回经办列表」，切到「已处理」能看到刚处理完的那条。

#### 8.2 前端代码位置

| 内容 | 路径 |
|------|------|
| 左侧菜单「经办」 | `web/src/layouts/MainLayout.vue` |
| 路由 `/handling`、`/handling/:flowId`（桌面布局 children） | `web/src/router/index.js` |
| 经办列表页 | `web/src/views/handling/HandlingList.vue` |
| 经办详情页（上面经办信息，最下面审批流信息） | `web/src/views/handling/HandlingDetail.vue` |
| 审批接口封装（复用） | `web/src/api/approval.js` |
| 状态中文与颜色（复用移动端） | `web/src/views/mobile/labels.js` |
