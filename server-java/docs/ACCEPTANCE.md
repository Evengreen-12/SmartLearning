# 验收报告

生成时间：2026-12-10
范围：将「知行课堂 SmartLearning」认证后端从 Python FastAPI 迁移为 Java Servlet + JDBC + MySQL，
不改动 Android 客户端代码。

> **状态更新（2026-12-10 16:50）**：`config/application.properties` 已填写，
> Java 后端已实际部署到项目专用 Tomcat 9.0.115（HTTP 8080 / 关闭 8055），
> `/api/v1/health` 与 `/api/v1/health/db` 均通过，MySQL 现有数据未改动。
> 一键启动方式见 [README](../README.md)；下文中「待人工补充配置」等表述为首次生成时的历史记录。

---

## 1. 结论摘要

| 项目 | 状态 | 说明 |
| --- | --- | --- |
| Java 后端代码实现 | ✅ 通过 | 9 个 REST 端点、统一异常、JWT 认证、验证码、Refresh Token 轮换 |
| 编译与 WAR 打包 | ✅ 通过 | `target/smartlearning.war`，约 14.9 MB |
| 自动化测试 | ✅ 通过 | 49 个测试，0 失败、0 错误 |
| 部署到 Tomcat 9 | ✅ 通过（流程） | WAR 成功部署，启动校验按预期 fail-fast |
| 业务接口真实运行验证 | ⛔ 待人工补充配置 | 需填写数据库密码与 JWT/OTP 密钥（安全策略禁止代填真实密钥） |
| 真实 MySQL 数据库级并发测试 | ⛔ 待人工授权 | 需 root 创建独立测试库 |
| 真实 SMTP 发信 | ⛔ 待人工填写授权码 | 测试使用假邮件服务，未伪造成功 |
| Android 联调 | ⛔ 待前端改 Base URL | 本次按要求未修改 App |

---

## 2. 环境检查结果

| 组件 | 实际环境 | 结论 |
| --- | --- | --- |
| 操作系统 | Windows（PowerShell 5.1） | ✅ |
| JDK | 21.0.10 | ✅ 编译目标 release 17 |
| Maven | 3.9.11（项目 Maven Wrapper 自动下载） | ✅ |
| Tomcat | 9.0.115（`javax.servlet`） | ✅ 与实现匹配；未使用 Tomcat 10 |
| MySQL | 8.4.8，端口 3306 | ✅ 表结构与原 Alembic 迁移完全一致 |
| Maven 仓库 | 阿里云镜像连通 | ✅ |

数据库现状（只读检查）：`users` / `email_verification_codes` / `auth_sessions` 三张表存在，
字符集 `utf8mb4_0900_ai_ci`，现有 1 个学生账号，其密码哈希为
`$argon2id$v=19$m=65536,t=3,p=4$...`，与 Java 侧 Argon2id 参数一致。

---

## 3. 交付物

| 路径 | 说明 |
| --- | --- |
| `server-java/pom.xml` | Maven WAR 工程 |
| `server-java/src/main/java/...` | 全部后端实现（无 Spring / MyBatis / Hibernate） |
| `server-java/src/main/webapp/WEB-INF/web.xml` | Servlet / Filter 映射与错误页 |
| `server-java/src/test/java/...` | 49 个自动化测试 |
| `server-java/config/application.example.properties` | 配置模板（无真实密钥） |
| `server-java/database/` | schema.sql、迁移 V001、seed.sql、测试库授权脚本 |
| `server-java/scripts/` | setup / init-db / deploy / start / stop / check |
| `server-java/docs/` | API、部署、测试、迁移、验收文档 |
| `server-java/mvnw.cmd` + `.mvn/` | Maven Wrapper，队友无需预装 Maven |

---

## 4. 功能核对

| 需求 | 实现位置 | 状态 |
| --- | --- | --- |
| 发送邮箱验证码 | `EmailCodeServlet` / `VerificationService.sendCode` | ✅ |
| 注册（学生/教师） | `RegisterServlet` / `AuthService.register` | ✅ |
| 账号密码登录 | `LoginPasswordServlet` | ✅ |
| 邮箱验证码登录 | `LoginEmailCodeServlet` | ✅ |
| 刷新令牌 | `RefreshServlet` / `AuthService.refresh` | ✅ |
| 当前用户 | `MeServlet` + `AuthFilter` | ✅ |
| 退出登录 | `LogoutServlet` | ✅ |
| 重置密码 | `PasswordResetServlet` | ✅ |
| 健康检查（含数据库） | `HealthServlet` / `DatabaseHealthServlet` | ✅ |
| 统一 JSON 错误（含 404/405/500） | `ExceptionHandlingFilter` / `ErrorPageServlet` | ✅ |
| 中文 UTF-8 | `EncodingFilter` + 全链路 UTF-8 | ✅ |

---

## 5. 安全要求核对（逐项）

| 要求 | 实现证据 |
| --- | --- |
| 密码使用 Argon2id，兼容历史哈希 | `PasswordHasher`（BC Argon2id，m=65536,t=3,p=4,v=19），`PasswordHasherCompatibilityTest` 用 Python 生成的真实哈希验证通过 |
| 邮箱验证码 6 位、5 分钟 | `OtpService.generateCode`、`OTP_EXPIRE_SECONDS` |
| 验证码不落明文 | 仅保存 HMAC-SHA256 摘要，响应与日志均无验证码 |
| 60 秒重发限制 | `sendCode` 查询最近记录，返回 42901 |
| 单码失败 5 次限制，失败次数独立提交 | `consumeCode` + `incrementFailedAttemptsSeparately` |
| 邮箱 + IP 24 小时限额 | `EMAIL_DAILY_LIMIT` / `IP_DAILY_LIMIT` |
| 原子消费防并发 | `EmailVerificationDao.atomicConsume`（`WHERE consumed_at IS NULL` + rowcount） |
| Refresh Token 轮换 | `AuthService.refresh` 每次撤销旧会话并签发新令牌 |
| 令牌族重用检测 | `family_id` + `revokeFamily`；`SELECT ... FOR UPDATE` 防并发 |
| 账号密码登录不泄露账号是否存在 | 统一 40101 |
| 管理员权限不通过请求传入 | 角色来自数据库，`UserPublic` 不含权限字段 |
| JWT 只接受 HS256 | `TokenService` 校验 header alg、issuer、type、sid、jti |
| SQL 注入防护 | 全部 `PreparedStatement`，无字符串拼接 |
| 不向客户端返回堆栈/SQL/密钥 | `ExceptionHandlingFilter` 统一兜底 |
| 密码/密钥/授权码不入库不入 Git | 外部配置文件 + `.gitignore`；WAR 内无 `application.properties`（已检查） |
| 启动缺少配置明确失败 | `AppConfig.validate()`；Tomcat 日志已实测输出明确原因 |
| SMTP 失败不伪造成功 | `SmtpEmailService` 抛异常 → 50201 |
| 不自动删除已有数据库/数据 | 脚本仅 `CREATE TABLE IF NOT EXISTS` / `INSERT ... WHERE NOT EXISTS` |

---

## 6. 自动化测试证据

```
ApiIntegrationTest             Tests run: 38, Failures: 0, Errors: 0
AppConfigTest                  Tests run:  3, Failures: 0, Errors: 0
OtpServiceTest                 Tests run:  3, Failures: 0, Errors: 0
PasswordHasherCompatibilityTest Tests run: 4, Failures: 0, Errors: 0
VerificationConcurrencyTest    Tests run:  1, Failures: 0, Errors: 0
合计                           Tests run: 49, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

覆盖：注册与规范化、重复用户名/邮箱、两种登录、令牌过期/无效/撤销、刷新轮换与重用、
登出、重置密码与全量会话撤销、验证码错误/过期/用途不匹配/重复使用/次数超限/限流、
SMTP 失败、404/405、中文、配置缺失 fail-fast、Python 历史密码哈希兼容、8 线程并发消费。

报告目录：`target/surefire-reports/`。

---

## 7. 构建与部署验证

- `mvnw.cmd clean package` 成功，产物 `target/smartlearning.war`（14,869,464 字节）。
- WAR 内含：`bcprov`、Jackson、jjwt、jakarta.mail、`mysql-connector-j`、`web.xml`；
  **不含**任何 `application.properties` 或 `.env`。
- 已部署到项目专用 Tomcat（`tomcat-base/`，HTTP 8080、shutdown 8055，不修改全局 Tomcat）。
- 实际启动日志（证明打包正确、配置缺失时明确失败，而不是带默认密钥启动）：

```
10-Dec-2026 15:29:10.554 信息 [main] HostConfig.deployWAR 正在部署web应用程序存档文件[ROOT.war]
10-Dec-2026 15:29:10.942 严重 [main] AppBootstrap.contextInitialized
  知行课堂 SmartLearning 后端启动失败：缺少必填配置项：JWT_SECRET_KEY
10-Dec-2026 15:29:10.958 严重 [main] StandardContext.startInternal 由于之前的错误，Context[]启动失败
```

- 已执行 `shutdown.bat` 关闭，端口 8080 已释放。

---

## 8. 阻塞项与人工补充步骤

### 8.1 必填配置（阻塞业务接口运行）

`server-java/config/application.properties` 当前为模板，以下为空：

```properties
DB_PASSWORD=
DB_MIGRATION_PASSWORD=
JWT_SECRET_KEY=
OTP_SECRET_KEY=
SMTP_PASSWORD=
SMTP_FROM_EMAIL=
SMTP_USERNAME=
```

原因：项目安全要求禁止把真实数据库密码、SMTP 授权码、JWT/OTP 密钥写入代码或由工具代填；
本次也未读取 `server/.env` 中的真实值。

人工操作（约 2 分钟）：

1. 编辑 `server-java/config/application.properties`；
2. 如需保留原 FastAPI 签发的令牌/验证码，请把 `JWT_SECRET_KEY`、`OTP_SECRET_KEY`
   填写为 `server/.env` 中的**同值**；若不是同值，历史令牌会立即失效（业务仍可用）；
3. 依次执行：

```powershell
cd server-java
.\scripts\init-db.ps1   # 仅在需要演示账号/建表记录时执行（幂等）
.\scripts\run.ps1       # 一键检查、构建、部署、启动并等待健康检查
.\scripts\check.ps1     # 自检环境、数据库、部署与接口
```

4. `check.ps1` 应显示数据库、健康检查全部通过；随后用 Android App 注册/登录验证。

### 8.2 真实 MySQL 并发测试（可选，需管理员）

应用账号没有创建数据库的权限（这是正确的权限设计）。若需要 MySQL 引擎级并发验证：

```powershell
mysql -h 127.0.0.1 -P 3306 -u root -p < database/create_test_database.sql
```

然后在 `smartlearning_test` 中执行并发刷新、并发消费验证码、并发注册等场景。
在完成前，不应把「MySQL 并发测试」标记为通过。

### 8.3 真实邮件发送

需要 QQ 邮箱等 SMTP 授权码（非登录密码）。未填写时：
发送验证码仍返回 200，但按防枚举策略不会真正发信；
若 SMTP 配置了但连接失败，接口会返回 50201，不会伪造成功。

### 8.4 Android 联调

前端同学仅需把 Base URL 改为：

- 模拟器：`http://10.0.2.2:8080/`
- 真机：`http://<电脑局域网 IP>:8080/`

接口路径 `/api/v1/auth/...` 与字段均未变化。本次未修改 App 源码。

---

## 9. 已知差异与后续建议

| 项目 | 说明 |
| --- | --- |
| 404 / 405 的 JSON `code` | 使用 HTTP 状态码本身（404/405），与原 FastAPI 默认结构不同，但保证了 JSON 结构统一 |
| 422 `detail` | `loc/msg/type` 为近似等价；Android 只展示 `message`，不影响使用 |
| 连接管理 | 当前使用 DriverManager + try-with-resources（课程项目规模足够）；后续可透明替换为 Tomcat DataSource |
| 过期数据清理 | 未实现定时清理，与原后端行为一致；建议生产环境增加每日任务 |
| 登录失败限流 | 原后端未实现，本次保持一致（防枚举由统一 40101 实现） |

## 10. 回退方案

1. `.\scripts\stop.ps1` 停止 Java 版；
2. 启动原 FastAPI；
3. Android Base URL 切回原地址；
4. 数据库无需回滚（Java 版只新增 `schema_migrations` 表，业务数据未被删除或改写）。

详见 `docs/MIGRATION.md`。
