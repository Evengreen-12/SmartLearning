# server-java — 知行课堂 SmartLearning 认证后端（Java Servlet）

本目录是「知行课堂」Android 客户端认证模块的 Java 版后端，使用
**Java Servlet + JDBC + MySQL** 实现，不依赖 Spring / Spring Boot / MyBatis / Hibernate。

- 运行环境：JDK 17+（已在 JDK 21 验证）、Apache Tomcat **9.x**（`javax.servlet`）、MySQL 8.x
- 构建：Maven Wrapper（`mvnw.cmd`），队友无需预装 Maven
- 接口、错误码、响应结构、数据库表结构与原 FastAPI 后端保持一致
- 已有用户的 Argon2id 密码哈希可直接复用；使用相同密钥时原 Access Token 仍可用

> Android 客户端只需把 Retrofit Base URL 改为 `http://10.0.2.2:8080/`
> （真机改为电脑局域网 IP），接口路径 `/api/v1/...` 不变。

---

## 1. 一键启动（推荐）

Windows 下直接双击：

```text
server-java\run-backend.bat
```

或在 PowerShell 中执行：

```powershell
cd server-java
.\scripts\run.ps1
```

`run.ps1` 会依次完成：

1. 查找 JDK / Tomcat / Maven Wrapper；
2. 检查 `config/application.properties` 必填项；
3. 检查 MySQL 端口、数据库与业务表；
4. 源码有变化时自动构建（不每次都 `clean`），否则复用现有 WAR；
5. 需要时安全部署 WAR 到项目专用 Tomcat；
6. 服务未运行时启动，已运行且健康时直接复用；
7. 等待 `/api/v1/health` 与 `/api/v1/health/db` 通过；
8. 输出本机、Android 模拟器和局域网访问地址。

常用参数：

```powershell
.\scripts\run.ps1 -SkipTests      # 构建时跳过 63 个自动化测试
.\scripts\run.ps1 -Rebuild        # 强制重新构建
.\scripts\run.ps1 -ForceRestart   # 即使已在运行也重启
```

> 如果你的终端提示「无法将 powershell 项识别为 cmdlet」，说明系统 PATH 中没有
> powershell.exe。这不是项目问题：直接双击 `run-backend.bat` 即可，它会用绝对路径定位 PowerShell。

启动后的地址：

| 用途 | 地址 |
| --- | --- |
| 本机 | `http://127.0.0.1:8080/` |
| Android 模拟器 | `http://10.0.2.2:8080/` |
| 真机 / 局域网 | `http://<电脑局域网 IP>:8080/` |
| 健康检查 | `http://127.0.0.1:8080/api/v1/health` |
| 数据库健康检查 | `http://127.0.0.1:8080/api/v1/health/db` |

---

## 2. 首次部署（新电脑 / 新数据库）

```powershell
cd server-java

# 1) 生成配置模板（已有 config/application.properties 时不会覆盖）
copy config\application.example.properties config\application.properties

# 2) 填写必填项（文件已被 Git 忽略，禁止提交）
#    DB_PASSWORD / DB_MIGRATION_PASSWORD
#    JWT_SECRET_KEY（至少 32 字符）
#    OTP_SECRET_KEY（至少 16 字符）
#    SMTP_*（真实发送邮箱验证码时需要）

# 3) 仅在全新数据库首次部署时执行（只建表 / 补演示数据，不删已有数据）
.\scripts\init-db.ps1

# 4) 一键启动
.\scripts\run.ps1
```

已有数据库（例如从 FastAPI 版本迁移过来）**不要**执行 `init-db.ps1`，直接 `run.ps1` 即可；
`run.ps1` 会检查 `users` / `email_verification_codes` / `auth_sessions` 是否存在。

---

## 3. 环境自动发现

脚本按以下顺序查找 JDK / Tomcat / MySQL 客户端，找到后写入 `config/local.env`
（Git 忽略），后续启动直接复用，不再扫描磁盘：

1. `config/local.env`（项目本地配置，优先级最高）；
2. 系统环境变量 `JAVA_HOME` / `CATALINA_HOME` / `MYSQL_CLIENT`；
3. 项目内 `.runtime`、`tools` 目录；
4. 常见安装目录（Program Files、各磁盘根目录及其 `Software` / `tools` / `dev` 等子目录）；
5. 均未找到时，明确提示缺少的软件及配置方法。

Tomcat 只接受 **9.x**。若只找到 Tomcat 10/11，脚本会明确报错而不会随意使用
（Tomcat 10+ 使用 `jakarta.servlet`，本项目不兼容）。

`config/local.env` 示例（本机路径不会提交到 Git）：

```properties
JAVA_HOME=D:\path\to\jdk-21
CATALINA_HOME=D:\path\to\apache-tomcat-9.0.x
MYSQL_CLIENT=D:\path\to\mysql\bin\mysql.exe
SERVER_PORT=8080
SERVER_SHUTDOWN_PORT=8055
```

`config/local.env.example` 是可提交的模板，只包含占位路径，不含任何个人电脑路径。

---

## 4. 脚本说明

| 脚本 | 作用 | 是否修改数据库 |
| --- | --- | --- |
| `scripts/run.ps1` | **一键启动**：检查 → 按需构建 → 部署 → 启动 → 健康检查 | 否 |
| `scripts/setup.ps1` | 环境检查，自动发现并写入本地路径 | 否 |
| `scripts/init-db.ps1` | 执行 `schema.sql` + `seed.sql`（幂等，只建表不删数据） | 是（仅建表 / 演示数据） |
| `scripts/deploy.ps1` | `mvn clean package`（含 63 个测试）+ 部署 WAR | 否 |
| `scripts/start.ps1` | 启动已部署的 WAR，等待健康检查 | 否 |
| `scripts/stop.ps1` | 通过独立关闭端口停止项目专用 Tomcat | 否 |
| `scripts/check.ps1` | 自检环境、数据库、部署与接口 | 否 |

`deploy.ps1 -SkipTests` 可跳过测试（仅限本地快速迭代，交付前应完整执行一次）。

---

## 5. 项目专用 Tomcat（与实验课隔离）

- 只复制 Tomcat 的 `conf` 到项目下 `tomcat-base/`，作为独立 `CATALINA_BASE`；
- 使用独立 HTTP 端口（默认 8080）与关闭端口（默认 8055）；
- 不修改 `CATALINA_HOME/webapps` 下实验课已有的项目；
- 停止脚本只关闭本项目实例，不会误停其他 Tomcat / Java 程序；
- 以 `ROOT` 上下文部署，Android 只需改主机和端口；
- 通过 `-Dsmartlearning.config=<绝对路径>` 读取外部配置，WAR 内不含任何密钥。

详见 [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)。

---

## 6. 停止 / 重启 / 重新部署

```powershell
.\scripts\stop.ps1                 # 停止项目专用 Tomcat
.\scripts\run.ps1 -ForceRestart    # 重启并保留最新代码
.\scripts\deploy.ps1               # 全量构建 + 测试 + 重新部署（不自动启动）
.\scripts\check.ps1                # 查看运行状态与接口健康
```

修改源码后直接再运行 `.\scripts\run.ps1` 即可：脚本比较源码与 WAR 时间、
以及本地 WAR 与已部署 WAR 的 SHA256，确保不会运行过期代码。

---

## 7. 队友 / 两台电脑

- **各自独立部署**：队友拉取代码后，只需填写自己的 `config/application.properties`，
  执行 `run.ps1`；脚本会自动发现他电脑上的 JDK / Tomcat / MySQL 路径。
- **共用同一后端**：只在其中一台电脑启动后端，另一台把 Android Base URL 改为
  该电脑的局域网 IP（启动日志会打印可用地址），并确保防火墙放行 8080。
  两台电脑需处于同一局域网。

---

## 8. 常见问题

| 现象 | 原因与处理 |
| --- | --- |
| `无法将“powershell”项识别为 cmdlet` | 系统 PATH 缺少 PowerShell 目录。双击 `run-backend.bat`，或把 `%SystemRoot%\System32\WindowsPowerShell\v1.0` 加入 PATH |
| `未找到 Tomcat` / 提示只找到 Tomcat 10+ | 安装 Tomcat 9.x，或在 `config/local.env` 填写 `CATALINA_HOME` |
| 端口 8080 被占用 | 脚本不会强杀进程；关闭占用程序，或在 `config/local.env` 修改 `SERVER_PORT` |
| 健康检查 502 / 代理错误 | 本机代理可能拦截 127.0.0.1。用 `curl.exe --noproxy "*" http://127.0.0.1:8080/api/v1/health` 验证；脚本内部已禁用代理 |
| 启动提示缺少配置项 | 按提示补齐 `config/application.properties`，不会输出密钥值 |
| 数据库连接失败 | 确认 MySQL 服务运行、`DB_USER/DB_PASSWORD` 正确；全新库先执行 `init-db.ps1` |
| 登录/注册返回 50201 | SMTP 未配置或授权码错误，查看 `tomcat-base/logs/catalina.*.log` |

日志目录：`tomcat-base/logs/`（`catalina.YYYY-MM-DD.log`、`localhost.YYYY-MM-DD.log`）。

---

## 9. 测试与文档

```powershell
.\mvnw.cmd clean package
```

- 共 **63** 个自动化测试（嵌入式 Tomcat 真实 HTTP + H2 MySQL 兼容模式）；
- 覆盖注册、两种登录、刷新令牌轮换与重用检测、登出、重置密码、验证码全流程、
  错误码、配置缺失 fail-fast、Python 历史密码哈希兼容、并发消费；
- 学生端业务：课程订阅、学习进度区间覆盖率、取题脱敏、客观题判分、重复交卷、
  正式卷成绩发布、越权访问、讨论权限、推荐排除已订阅、学情聚合。

文档：

- [API 契约](docs/API.md)
- [部署与运维](docs/DEPLOYMENT.md)
- [测试说明](docs/TESTING.md)
- [从 FastAPI 迁移](docs/MIGRATION.md)
- [验收报告](docs/ACCEPTANCE.md)
