# 知行课堂 SmartLearning

两人协作的 Android 课程设计项目：在线学习平台客户端 + 认证后端。

```text
Android Kotlin + Jetpack Compose + Retrofit/OkHttp  →  Tomcat 9 + Java Servlet + JDBC  →  MySQL 8
```

当前已完成**公共认证模块**与**学生端全部业务**：课程广场 / 订阅 / 视频学习与进度、首页待办与公告、在线考试（五题型）、
成绩与错题、讨论区、智能推荐、学情分析、个人中心与学习资产、AI 助教。学生端页面全部使用真实 Tomcat + MySQL 数据。

---

## 1. 目录结构

```text
SmartLearning/
├─ app/                 Android 客户端（唯一正式 Android 工程）
├─ gradle/              Gradle Wrapper 与版本目录（libs.versions.toml）
├─ gradlew / gradlew.bat
├─ build.gradle.kts
├─ settings.gradle.kts
├─ gradle.properties
├─ server-java/         Java Servlet 后端（唯一正式服务端工程）
│  ├─ scripts/         run / deploy / start / stop / check / setup / init-db 脚本
│  ├─ config/          配置模板（真实配置文件已被 Git 忽略）
│  ├─ database/        schema.sql、seed.sql、迁移脚本、测试库脚本
│  ├─ src/             Java 源码与测试
│  └─ docs/            API、部署、测试、迁移、验收文档
├─ docs/               项目级文档
├─ README.md
└─ .gitignore
```

前后端独立编译、独立运行、独立调试。

---

## 2. 技术栈与版本

| 组件 | 版本 |
| --- | --- |
| Kotlin / AGP / Gradle | 2.0.21 / 8.7.3 / 8.9（Wrapper 已提交） |
| Compose BOM / Material 3 | 2024.12.01 |
| Retrofit / OkHttp / Gson | 2.11.0 / 4.12.0 / 2.10.1 |
| minSdk / targetSdk / compileSdk | 30 / 30 / 35 |
| JDK | 17 或 21 |
| Tomcat | **9.x（javax.servlet，不能使用 10/11）** |
| MySQL | 8.0.16+ |

Android 包名：`com.zhixing.smartlearning`
后端接口前缀：`/api/v1/`

---

## 3. 环境要求（新电脑准备一次）

| 软件 | 要求 | 说明 |
| --- | --- | --- |
| Android Studio | 较新稳定版 | 自带 JDK 21，可直接用于 Android 构建 |
| JDK | 17 或 21 | 后端编译与 Tomcat 运行需要 |
| Apache Tomcat | 9.x | 解压即用，无需加入 PATH |
| MySQL | 8.x | 需开启服务，记住 root 密码 |
| Git | 任意较新版本 | 拉取代码 |

> 不需要安装 Maven（项目自带 Maven Wrapper）、不需要 Python/Conda。

脚本会自动查找 JDK / Tomcat / MySQL，找到后把路径写入 `server-java/config/local.env`
（该文件已被 Git 忽略，不会上传）。自动查找失败时，按第 7 节手动填写即可。

---

## 4. 第一步：获取代码

```powershell
git clone https://github.com/Evengreen-12/SmartLearning.git
cd SmartLearning
```

用 Android Studio 打开**仓库根目录**（不是 `app/`，也不是 `server-java/`），等待 Gradle Sync 完成。
Android Studio 会自动生成属于你自己电脑的 `local.properties`（已被 Git 忽略，不要提交）。

---

## 5. 第二步：创建数据库与账号

用 MySQL 管理员账号（root）执行以下 SQL（把 `<...>` 替换成你自己的密码）：

```sql
CREATE DATABASE IF NOT EXISTS smartlearning
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- 应用运行账号：只给业务数据读写权限
CREATE USER IF NOT EXISTS 'smartlearning_app'@'127.0.0.1' IDENTIFIED BY '<应用密码>';
GRANT SELECT, INSERT, UPDATE, DELETE ON smartlearning.* TO 'smartlearning_app'@'127.0.0.1';

-- 迁移账号：仅在初始化/升级表结构时使用
CREATE USER IF NOT EXISTS 'smartlearning_migrator'@'127.0.0.1' IDENTIFIED BY '<迁移密码>';
GRANT ALL PRIVILEGES ON smartlearning.* TO 'smartlearning_migrator'@'127.0.0.1';

FLUSH PRIVILEGES;
```

> 不要使用 root 作为应用运行账号。
> 如需运行 Java 后端自动化测试，再执行 `server-java/database/create_test_database.sql` 创建 `smartlearning_test` 独立测试库。

---

## 6. 第三步：初始化数据库

```powershell
cd server-java
copy config\application.example.properties config\application.properties
```

先在 `config/application.properties` 中填写 `DB_USER / DB_PASSWORD / DB_MIGRATION_USER / DB_MIGRATION_PASSWORD`
（第 7 节有完整说明），然后执行：

```powershell
.\scripts\init-db.ps1
```

- 只执行 `CREATE TABLE IF NOT EXISTS` 与 `INSERT ... WHERE NOT EXISTS`；
- **不会** DROP / TRUNCATE / DELETE，不会清空已有用户；
- 可重复执行，适合首次部署和后续升级表结构；
- 会写入两个公开的本地演示账号：

| 角色 | 账号             | 密码 |
| --- |----------------| --- |
| 学生 | `demo_student` | `Student123456` |
| 教师 | `demo_teacher` | `Teacher123456` |
| 学生 | `student1`     | `Student123456` |
| 教师 | `teacher1`     | `Teacher123456` |

演示账号仅用于本地开发/答辩演示，与真实注册账号互不影响。

已有数据库（例如从旧后端迁移）**不要**执行 `init-db.ps1`，直接进行第 8 节启动即可。

---

## 7. 第四步：创建后端配置文件

```powershell
copy config\application.example.properties config\application.properties
```

`config/application.properties` 已被 Git 忽略，**禁止提交**。必填项：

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

生成随机密钥（PowerShell，执行两次，分别粘贴）：

```powershell
[guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
```

本机路径配置（可选，脚本会自动发现并写入 `config/local.env`）：

```properties
JAVA_HOME=C:\path\to\jdk-21
CATALINA_HOME=C:\path\to\apache-tomcat-9.0.x
MYSQL_CLIENT=C:\path\to\mysql\bin\mysql.exe
SERVER_PORT=8080
SERVER_SHUTDOWN_PORT=8055
```

### QQ 邮箱 SMTP（真实发送邮箱验证码）

1. 登录 QQ 邮箱 → 设置 → 账号 → 开启「POP3/IMAP/SMTP 服务」；
2. 按提示获取**授权码**（不是 QQ 登录密码）；
3. 填写：

```properties
SMTP_HOST=smtp.qq.com
SMTP_PORT=465
SMTP_USERNAME=你的QQ邮箱
SMTP_PASSWORD=<授权码>
SMTP_FROM_EMAIL=你的QQ邮箱
SMTP_FROM_NAME=知行课堂
SMTP_USE_SSL=true
SMTP_USE_STARTTLS=false
```

未配置 SMTP 时，注册/登录仍可用，但收不到真实验证码。
Android 客户端**不直接发邮件**，验证码由后端生成并发送。

---

## 8. 第五步：一键启动后端

Windows 下双击：

```text
server-java\run-backend.bat
```

或在 PowerShell 中：

```powershell
cd server-java
.\scripts\run.ps1
```

脚本依次完成：查找 JDK/Tomcat/Maven Wrapper → 检查配置 → 检查 MySQL 与业务表 →
源码有变化才构建（不每次 clean）→ 需要时部署 WAR → 启动项目专用 Tomcat →
等待健康检查通过 → 输出访问地址。

常用参数：

```powershell
.\scripts\run.ps1 -SkipTests      # 构建时跳过 63 个测试
.\scripts\run.ps1 -Rebuild        # 强制重新构建
.\scripts\run.ps1 -ForceRestart   # 即使已在运行也重启
.\scripts\stop.ps1                # 停止后端
.\scripts\check.ps1               # 查看运行状态
```

项目使用独立 `CATALINA_BASE`（`server-java/tomcat-base`）、独立端口 8080 和关闭端口 8055，
不会影响实验课已有的 Tomcat 项目。

---

## 9. 第六步：后端健康检查

```powershell
curl.exe --noproxy "*" http://127.0.0.1:8080/api/v1/health
curl.exe --noproxy "*" http://127.0.0.1:8080/api/v1/health/db
```

预期均返回 HTTP 200。若本机开了代理，务必带 `--noproxy "*"`，否则可能得到代理返回的 502。

| 用途 | 地址 |
| --- | --- |
| 本机 | `http://127.0.0.1:8080/` |
| Android 模拟器 | `http://10.0.2.2:8080/` |
| 真机 / 局域网 | `http://<电脑局域网 IP>:8080/` |

---

## 10. 第七步：运行 Android 并测试

```powershell
.\gradlew.bat clean assembleDebug     # 编译 Debug APK
.\gradlew.bat testDebugUnitTest       # 59 项单元测试
```

- APK 输出：`app/build/outputs/apk/debug/app-debug.apk`；
- 也可用 Android Studio 直接 Run `app`；
- 模拟器需 Android 11（API 30）及以上。

测试流程：

1. 启动后端（第 8 节），确认模拟器默认地址 `http://10.0.2.2:8080/`；
2. 注册学生/教师账号，收件邮箱填**你自己的真实邮箱**，等待后端发送验证码；
3. 用验证码完成注册，再用密码登录；
4. 测试「邮箱验证码登录」「找回密码」「退出登录」；
5. 在 MySQL 中确认 `users` 表出现新记录。

模拟器可直接访问 `10.0.2.2`；真机需要让手机和电脑处于同一局域网，
并把后端地址改成电脑局域网 IP（见第 11 节），同时放行防火墙 8080 端口。

---

## 11. 切换后端地址（共享联调模式）

后端地址只在 `app/build.gradle.kts` 的 `API_BASE_URL` 一处配置（默认 `http://10.0.2.2:8080/`），
无需改业务代码，构建时覆盖：

```powershell
.\gradlew.bat assembleDebug -PapiBaseUrl=http://192.168.1.100:8080/
```

或在 `gradle.properties` 中加一行 `apiBaseUrl=http://192.168.1.100:8080/`。

共享联调模式：两人只启动**同一台**电脑上的 Tomcat，另一台电脑的 Android 连该电脑局域网 IP，
双方使用同一个 MySQL。此时队友只需填写自己的收件邮箱，不需要知道服务器 SMTP 授权码。

> 切换后端后旧 Token 会被丢弃，需要重新登录。Debug 构建允许明文 HTTP，Release 不放开。

---

## 12. 测试与构建命令

```powershell
# 后端：完整构建（63 个自动化测试）+ WAR
cd server-java
.\mvnw.cmd clean package

# 后端：全量构建并部署
.\scripts\deploy.ps1

# Android
.\gradlew.bat clean assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

- Android 单元测试 59 项、Java 后端测试 63 项，均为有效覆盖，不要通过删除测试来“通过”；
- `targetSdk=30` 的 Lint 提示按课程要求保留，不擅自升级课程目标版本。

新增业务时：

- Android 网络层：`app/src/main/java/com/zhixing/smartlearning/data/network/`
- 后端 Servlet：`server-java/src/main/java/com/zhixing/smartlearning/servlet/`，
  并在 `src/main/webapp/WEB-INF/web.xml` 注册路由；
- 接口契约：`server-java/docs/API.md`。

---

## 13. Git 分支协作

```text
main                    最终稳定分支
dev                     集成分支（两人成果先合到 dev）
feature/auth-ui         Android 客户端分支
feature/backend-foundation  后端分支
```

日常流程：

```powershell
git checkout dev
git pull origin dev
git checkout -b feature/<你的功能>
# ... 开发并提交 ...
git push -u origin feature/<你的功能>
```

然后在 GitHub 上发起 Pull Request 合入 `dev`。不要直接向 `main` 推送，不要 force push。

首次推送前确认没有提交 `config/application.properties`、`config/local.env`、`.env`、
`local.properties`、签名文件或日志。

---

## 14. 常见异常

| 现象 | 原因与处理 |
| --- | --- |
| `无法将“powershell”项识别为 cmdlet` | 系统 PATH 缺少 PowerShell 目录；双击 `run-backend.bat` 即可，它用绝对路径定位 PowerShell |
| `未找到 Tomcat` | 安装 Tomcat **9.x**，或在 `config/local.env` 填写 `CATALINA_HOME` |
| 提示只找到 Tomcat 10/11 | 本项目使用 `javax.servlet`，不兼容 Tomcat 10+，请装 9.x |
| 端口 8080 被占用 | 脚本不会强杀进程；关闭占用程序，或改 `local.env` 的 `SERVER_PORT` |
| 健康检查 502 | 本机代理拦截了 127.0.0.1，用 `curl.exe --noproxy "*" ...` 重试 |
| 启动提示缺少配置 | 按提示补齐 `config/application.properties`（脚本不打印密钥值） |
| 收不到验证码 | 检查 SMTP 授权码与 `tomcat-base/logs/` 日志；未配 SMTP 时不会真实发送 |
| 数据库连接失败 | 确认 MySQL 服务运行、账号密码正确；全新库先 `init-db.ps1` |
| Gradle Sync 失败 | 检查 Android Studio JDK 与网络；`local.properties` 由 IDE 自动生成 |

日志目录：`server-java/tomcat-base/logs/`。

---

## 15. 安全约定

- 密码、验证码不落盘、不打日志；Token 使用 Android Keystore（AES-256/GCM）加密后存储；
- 服务端只保存 Argon2id 密码哈希与令牌哈希；
- 客户端角色以服务端返回的 `role` 为准，不信任本地选择；
- 真实密钥、授权码、密码只存在于本机 `config/application.properties` / `config/local.env`，永不提交。

---

## 16. 交接状态

- [x] 前后端代码统一到仓库根目录，`app/` 与 `server-java/` 唯一；
- [x] Android 登录/注册/找回密码/会话管理可用，59 项单元测试通过；
- [x] 学生端课程、视频进度、考试、成绩、讨论、推荐、学情、个人中心均接入真实后端；
- [x] Java 后端 63 项自动化测试通过，WAR 可部署，健康检查与 MySQL 连接正常；
- [x] 一键启动、环境自动发现、数据库脚本、配置模板齐全；
- [ ] **视频画面 / AI / 直播**：依赖外网、AI Key、MediaMTX，当前环境未验证（见学生端测试报告）；
- [ ] **跨电脑可移植性**：脚本与文档已按新电脑设计，但尚未在第二台电脑实际部署验收。

学生端交付文档：

- [需求与完成情况](docs/STUDENT_REQUIREMENTS.md)
- [接口契约](docs/STUDENT_API.md)
- [数据库设计](docs/DATABASE_DESIGN.md)
- [测试报告](docs/STUDENT_TEST_REPORT.md)
- [验收清单](docs/STUDENT_ACCEPTANCE.md)
- [教师端接入](docs/TEACHER_INTEGRATION.md)
- [AI 辅助开发记录](docs/AI_ASSISTED_DEVELOPMENT.md)
- [在线考试答辩说明](docs/EXAM_DEFENSE.md)

详细后端说明见 [server-java/README.md](server-java/README.md) 与
[server-java/docs/DEPLOYMENT.md](server-java/docs/DEPLOYMENT.md)。
