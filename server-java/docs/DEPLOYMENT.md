# 部署与运维

## 1. 前置条件

| 组件 | 要求 | 已验证环境 |
| --- | --- | --- |
| 操作系统 | Windows 10/11（PowerShell 5.1 或更高） | Windows 11 + PowerShell 5.1 |
| JDK | 17 或 21 | JDK 21.0.10 |
| Maven | 3.9.x（可用仓库自带 Maven Wrapper） | 3.9.11 |
| Tomcat | **9.x（javax.servlet）**，不支持 Tomcat 10+ | 9.0.115 |
| MySQL | 8.0.16+（需 CHECK 约束） | 8.4.8 |
| 网络 | 首次构建需访问 Maven 仓库（已配置阿里云镜像） | 可用 |

> Tomcat 10 起使用 `jakarta.servlet`，本项目为 `javax.servlet`，请勿部署到 Tomcat 10/11。
> 脚本发现多个 Tomcat 时会优先选择 9.x，并明确报告不兼容实例。

---

## 2. 首次部署需要准备什么

1. 安装 JDK 17/21，并设置 `JAVA_HOME`（脚本也会自动查找常见安装位置）；
2. 安装 Apache Tomcat **9.x**（脚本只会使用它作为 `CATALINA_HOME`，
   不会修改其 `webapps`，也不会影响实验课项目）；
3. 安装并启动 MySQL 8.x；
4. 准备数据库账号（见第 3 节）；
5. 填写 `config/application.properties`（见第 3 节）。

项目自带 Maven Wrapper，**不需要**额外安装 Maven。

---

## 3. 本地运行配置

### 3.1 应用配置（含密钥，Git 忽略）

```powershell
copy config\application.example.properties config\application.properties
```

必填项：

```properties
DB_HOST=127.0.0.1
DB_PORT=3306
DB_NAME=smartlearning
DB_USER=smartlearning_app
DB_PASSWORD=<应用账号密码>

DB_MIGRATION_USER=smartlearning_migrator
DB_MIGRATION_PASSWORD=<迁移账号密码>

JWT_SECRET_KEY=<至少 32 字符随机串>
OTP_SECRET_KEY=<至少 16 字符随机串>
```

说明：

- `config/application.properties` 已被 `.gitignore` 忽略，禁止提交；
- 应用账号只需 `SELECT/INSERT/UPDATE/DELETE`，不要使用 root；
- 迁移账号仅 `scripts/init-db.ps1` 使用，应用运行时不读取；
- 与原 FastAPI 使用相同的 `JWT_SECRET_KEY` / `OTP_SECRET_KEY` 时，历史令牌与未过期验证码可继续使用；
- 环境变量可以覆盖任意配置项，优先级最高；
- 脚本只报告缺失项名称，**不会打印任何密钥、密码或授权码的值**。

SMTP（以 QQ 邮箱为例）：

```properties
SMTP_HOST=smtp.qq.com
SMTP_PORT=465
SMTP_USERNAME=你的QQ邮箱
SMTP_PASSWORD=<邮箱授权码，不是登录密码>
SMTP_FROM_EMAIL=你的QQ邮箱
SMTP_FROM_NAME=知行课堂
SMTP_USE_SSL=true
SMTP_USE_STARTTLS=false
SMTP_TIMEOUT_SECONDS=15
```

未填写 SMTP 时，注册与登录功能仍可用，但真实邮箱验证码不会发送（接口按防枚举策略返回成功）。

### 3.2 本机路径配置（Git 忽略）

脚本会自动查找 JDK / Tomcat / MySQL 客户端，并把首次确认有效的路径写入
`config/local.env`。你也可以手动创建，格式如下：

```properties
JAVA_HOME=C:\path\to\jdk-21
CATALINA_HOME=C:\path\to\apache-tomcat-9.0.x
MYSQL_CLIENT=C:\path\to\mysql\bin\mysql.exe
SERVER_PORT=8080
SERVER_SHUTDOWN_PORT=8055
```

查找顺序：

1. `config/local.env`（项目本地配置，优先级最高）；
2. 系统环境变量；
3. 项目内 `.runtime` / `tools` 目录；
4. 常见安装目录（Program Files、磁盘根目录及其 `Software` / `tools` / `dev` 等子目录）；
5. 找不到时明确提示缺失软件及配置方法。

`config/local.env.example` 是可提交的模板，仅含占位路径。
`config/local.env` 已被 Git 忽略，允许写当前电脑的真实路径。

---

## 4. 数据库初始化

### 4.1 全新数据库

1. 用管理员账号创建数据库与两个业务账号（示例，请替换密码）：

```sql
CREATE DATABASE smartlearning CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'smartlearning_app'@'127.0.0.1' IDENTIFIED BY '<应用密码>';
CREATE USER 'smartlearning_migrator'@'127.0.0.1' IDENTIFIED BY '<迁移密码>';
GRANT SELECT, INSERT, UPDATE, DELETE ON smartlearning.* TO 'smartlearning_app'@'127.0.0.1';
GRANT ALL PRIVILEGES ON smartlearning.* TO 'smartlearning_migrator'@'127.0.0.1';
FLUSH PRIVILEGES;
```

2. 执行初始化脚本：

```powershell
cd server-java
.\scripts\init-db.ps1
```

`init-db.ps1` 只执行 `CREATE TABLE IF NOT EXISTS` 与 `INSERT ... WHERE NOT EXISTS`：

- 不执行 `DROP DATABASE`、`TRUNCATE`、`DELETE`；
- 不删除、不修改已有表与已有用户数据；
- 可重复执行；
- 会拒绝在 `mysql` / `information_schema` 等系统库上执行。

### 4.2 已有数据库（例如从 FastAPI 版本迁移）

**不要**执行 `init-db.ps1`。直接运行 `run.ps1`，它会检查
`users` / `email_verification_codes` / `auth_sessions` 三张表是否存在。
现有用户、会话、验证码数据保持不变。

---

## 5. 一键启动

```powershell
cd server-java
.\scripts\run.ps1
```

Windows 用户也可以直接双击 `server-java\run-backend.bat`（内部复用 `run.ps1`）。

执行顺序：

1. 定位 JDK / Tomcat / Maven Wrapper；
2. 校验配置必填项；
3. 检查 MySQL 端口与业务表；
4. 源码变化时构建，否则复用 WAR；
5. 需要时部署 WAR（SHA256 与已部署 WAR 比较）；
6. 服务已运行时健康则复用，不重复启动；
7. 等待应用与数据库健康检查通过；
8. 输出访问地址。

参数：

```powershell
.\scripts\run.ps1 -SkipTests      # 构建时跳过测试
.\scripts\run.ps1 -Rebuild        # 强制重新构建
.\scripts\run.ps1 -ForceRestart   # 强制重启
```

> 不需要每次 `mvn clean`。源码未变化时直接复用 WAR；
> 源码变化时执行增量 `package` 并重新部署，避免运行过期代码。

### 5.1 关于 PowerShell 不在 PATH

部分电脑的系统 PATH 中没有
`%SystemRoot%\System32\WindowsPowerShell\v1.0`，导致：

- 命令行执行 `powershell -File ...` 报「无法将 powershell 项识别为 cmdlet」；
- `mvnw.cmd` 内部调用 `powershell` 失败。

处理方式：

- 双击 `run-backend.bat`（脚本用绝对路径定位 `powershell.exe`）；
- 或直接在已打开的 PowerShell 中执行 `.\scripts\run.ps1`；
- 项目脚本会自动把 PowerShell 目录补进当前进程的 PATH，`mvnw.cmd` 因此可正常工作。

---

## 6. 停止后端

```powershell
.\scripts\stop.ps1
```

通过项目专用 Tomcat 的独立关闭端口（默认 8055）停止，只影响本项目实例，
不会强杀其他 Java 进程，也不会误关实验课 Tomcat。

如果端口被其他程序占用，脚本会打印占用进程名与 PID，但**不会强制结束**。

---

## 7. 重新部署修改后的代码

```powershell
.\scripts\run.ps1                  # 自动检测源码变化并重新构建、部署、重启
```

或分步执行：

```powershell
.\scripts\deploy.ps1               # clean + 49 个测试 + 打包 + 部署（不自动启动）
.\scripts\start.ps1                # 启动已部署的 WAR
```

`deploy.ps1 -SkipTests` 可跳过测试，仅用于本地快速迭代。

---

## 8. 查看运行状态

```powershell
.\scripts\check.ps1
```

输出包括：PowerShell / JDK / Maven / Tomcat 版本、配置完整性（不输出密钥）、
MySQL 服务与端口、现有表与用户数量、WAR 时间与部署一致性、健康检查结果、访问地址。

也可以直接检查：

```powershell
curl.exe --noproxy "*" http://127.0.0.1:8080/api/v1/health
curl.exe --noproxy "*" http://127.0.0.1:8080/api/v1/health/db
```

> 本机若开启代理，务必加 `--noproxy "*"`，否则代理可能返回 502，被误判为后端异常。
> 项目脚本内部的 HTTP 检查已显式禁用代理。

---

## 9. Android 模拟器 / 真机连接

| 场景 | Base URL |
| --- | --- |
| 模拟器（与后端同机） | `http://10.0.2.2:8080/` |
| 真机（同一 Wi-Fi） | `http://<电脑局域网 IP>:8080/` |

`run.ps1` / `check.ps1` 会打印当前电脑可用的局域网地址。
若真机无法访问，检查 Windows 防火墙是否放行 8080，并确认手机与电脑在同一网段。

接口路径 `/api/v1/auth/...` 无需修改。若 App 使用明文 HTTP，需确认
`res/xml/network_security_config.xml` 与 `usesCleartextTraffic` 允许调试环境访问；
正式环境应使用 HTTPS。

---

## 10. 队友如何独立部署

1. 拉取代码（不包含 `config/application.properties`、`config/local.env`、`target/`、`tomcat-base/`）；
2. 安装 JDK 17/21、Tomcat 9.x、MySQL 8.x；
3. 复制 `config\application.example.properties` 为 `config\application.properties` 并填写；
4. 如果是全新数据库，执行 `.\scripts\init-db.ps1`；
5. 双击 `run-backend.bat` 或执行 `.\scripts\run.ps1`。

所有环境路径由脚本自动发现并写入各自电脑的 `config/local.env`，
文档和模板中不包含任何个人电脑绝对路径。

---

## 11. 两台电脑共享同一个后端

1. 只在其中一台电脑启动后端；
2. 另一台电脑的 Android 工程把 Base URL 改为
   `http://<后端电脑局域网 IP>:8080/`；
3. 确保两台电脑在同一局域网，且后端电脑防火墙放行 8080；
4. 数据库只需在运行后端的那台电脑上启动；
5. 若两台电脑都要独立开发，建议各自本地部署、各自使用自己的数据库，
   避免同时操作同一份用户数据。

---

## 12. 常见启动异常排查

| 现象 | 排查 |
| --- | --- |
| `无法将“powershell”项识别为 cmdlet` | 双击 `run-backend.bat`；或把 `%SystemRoot%\System32\WindowsPowerShell\v1.0` 加入 PATH |
| `未找到 Tomcat` | 安装 Tomcat 9.x；或在 `config/local.env` 写 `CATALINA_HOME` |
| 提示只找到 Tomcat 10+ | 本项目需要 Tomcat 9.x；不要把 WAR 部署到 Tomcat 10/11 |
| 端口 8080 被占用 | 根据提示关闭占用程序，或修改 `config/local.env` 的 `SERVER_PORT` |
| 启动失败提示「缺少必填配置项」 | 按提示补齐配置项名称对应的值（脚本不会打印值） |
| 健康检查 503 | `/health/db` 失败；检查 MySQL 服务、账号权限、库名 |
| 健康检查 502 / 代理错误 | 使用 `curl.exe --noproxy "*"`；脚本内部已禁用代理 |
| 注册返回 50201 | SMTP 未配置或授权码错误；查看日志中的 `MessagingException` 类型（不记录验证码） |
| 中文乱码 | 确认使用 UTF-8 请求头；数据库 `utf8mb4`；项目已统一 UTF-8 |
| 修改代码后仍是旧行为 | 执行 `.\scripts\run.ps1`，它会比较源码时间与 WAR 哈希并重新构建部署 |

日志目录：`tomcat-base/logs/`（`catalina.YYYY-MM-DD.log`、`localhost.YYYY-MM-DD.log`）。

---

## 13. 项目专用 Tomcat 说明

`run.ps1` / `deploy.ps1` 会：

1. 在项目下创建 `tomcat-base/`（`CATALINA_BASE`），只复制 `CATALINA_HOME/conf`；
2. 把 HTTP 端口改为 `SERVER_PORT`（默认 8080），shutdown 端口改为 `SERVER_SHUTDOWN_PORT`（默认 8055）；
3. 把 WAR 复制为 `tomcat-base/webapps/ROOT.war`，并清理旧的解压目录与 work 缓存；
4. 运行时通过 `CATALINA_OPTS=-Dsmartlearning.config=<绝对路径>` 指向外部配置；
5. 通过独立进程启动，关闭启动终端不会停止后端。

因此：

- 不会覆盖或删除 `CATALINA_HOME/webapps` 下已有的实验工程；
- 不会误关闭其他 Tomcat（shutdown 端口独立）；
- 不会因为复用旧 WAR 而运行过期代码；
- 8080 被占用时只报告占用进程，不会强杀。

---

## 14. 生产环境建议

1. 使用 HTTPS，应用不直接对公网暴露 8080；
2. 使用反向代理时开启 `TRUST_PROXY=true`，并确保只有可信代理能访问；
3. 数据库使用独立低权限账号，定期备份；
4. 为 `schema_migrations` 增加后续 `V002__xxx.sql` 迁移文件，按版本顺序执行；
5. 如需连接池，可在不改 DAO 的前提下把 `Database.getConnection()` 替换为容器 `DataSource`；
6. 定期清理过期 `email_verification_codes` 与 `auth_sessions`（当前保留数据，便于审计）。
