# 知行课堂 SmartLearning 启动手册

面向对象：接手本项目、需要在**本机 Windows** 上把后端 + 数据库 + Android 客户端跑起来的同学。

适用分支：`integration/full-system-local`（集成分支，含学生端 + 教师端）。

---

## 1. 前置软件与版本

| 软件 | 版本 | 本机路径示例 |
| --- | --- | --- |
| JDK | 21 | `D:\Software\JDK` |
| MySQL | 8.4 | `D:\Software\mysql-8.4.8-winx64\mysql-8.4.8-winx64` |
| Tomcat | 9.0.x（不能用 10/11，本项目为 `javax.servlet`） | `D:\Software\apache-tomcat-9.0.115-windows-x64\apache-tomcat-9.0.115` |
| Android SDK | platform-tools + emulator + API 30 镜像 | `D:\Software\AndrioSDK` |
| Android Studio | 可选，仅用于调试 | — |

> **第一个坑**：本机系统 `PATH` 不含 `C:\Windows\System32`，直接跑 `mvnw.cmd`、`powershell` 会“找不到命令”。每个新开的 PowerShell 窗口先执行：

```powershell
$env:PATH="C:\Windows\System32;C:\Windows;C:\Windows\System32\WindowsPowerShell\v1.0;"+$env:PATH
$env:JAVA_HOME="D:\Software\JDK"
```

---

## 2. 目录与配置文件

```
D:\AndroidProjects\SmartLearning_Integration
├─ app\                         Android 客户端
├─ server-java\                 Java 后端（Maven）
│  ├─ config\application.properties   数据库 / SMTP / AI 配置（gitignore）
│  ├─ config\local.env                JDK、Tomcat、MySQL 路径与口令（gitignore）
│  ├─ database\migrations\            V001–V004
│  ├─ scripts\                        init-db / deploy / start / run
│  └─ tomcat-base\                    项目专用 CATALINA_BASE（8080，shutdown 8055）
├─ server-live\                 直播服务（Spring Boot，8081，已接入主库 + ZEGO Token04）
├─ scripts\                     一键启停与三条链路验收脚本（start-all / stop-all / verify-*）
└─ docs\                        验收文档
```

这两个配置文件不在仓库里（含真实口令与密钥），从原工作区复制：

```powershell
copy D:\AndroidProjects\SmartLearning\server-java\config\application.properties `
     D:\AndroidProjects\SmartLearning_Integration\server-java\config\
copy D:\AndroidProjects\SmartLearning\server-java\config\local.env `
     D:\AndroidProjects\SmartLearning_Integration\server-java\config\
copy D:\AndroidProjects\SmartLearning\local.properties `
     D:\AndroidProjects\SmartLearning_Integration\
```

---

## 2.5 一键启动 / 停止（推荐）

主后端（8080）与直播服务（8081）都齐了之后，日常只需要两条命令：

```powershell
cd D:\AndroidProjects\SmartLearning_Integration
.\scripts\start-all.ps1      # MySQL 体检 → 启动/复用 Tomcat 8080 → 启动/复用直播 8081 → 健康检查
.\scripts\stop-all.ps1       # 停 8081（按端口定位 java 进程）→ 停 8080（调用 server-java\scripts\stop.ps1）
```

`start-all.ps1` 的几条约定：

| 行为 | 说明 |
| --- | --- |
| 幂等 | 8080 已在跑会提示“无需重复启动”；8081 已在监听会跳过，不会重复起进程 |
| 健康检查 | 8080 探 `/api/v1/courses?page=1&size=1`，8081 探 `/api/v1/live/health`，各自最多等 120/180 秒 |
| 直播配置 | 读 `server-live\config\application.properties`（含 DB 口令、JWT 密钥、ZEGO AppID/ServerSecret），该文件被 `server-live\.gitignore` 忽略，**不入库、不打印** |
| 日志 | 直播 `server-live\logs\live.out.log` / `live.err.log`；主后端 `server-java\tomcat-base\logs\` |
| 参数 | `-SkipLive` 只起主后端；`-Root` / `-JdkHome` 可改路径 |

停止脚本不会动 MySQL，也不会关模拟器——数据库常驻，模拟器用 `adb emu kill` 单独关。

---

## 3. 启动数据库

```powershell
# 1) 确认服务在跑（管理员 PowerShell）
Get-Service MySQL* | Select Name,Status

# 2) 初始化结构 + 迁移 + 种子数据（幂等，可重复执行）
cd D:\AndroidProjects\SmartLearning_Integration\server-java
.\scripts\init-db.ps1

# 3) 校验
mysql --host=127.0.0.1 --user=smartlearning_app --password=12345 --database=smartlearning `
      --default-character-set=utf8mb4 -e "SELECT * FROM schema_migrations;"
```

预期 `schema_migrations` 含 V001–V004 四条记录。

> 注意：`mysql.exe -uuser -ppass` 在部分 shell 会被误解析，建议使用长参数 `--host= --user= --password= --database=`。
> PowerShell 管道喂 SQL 会重编码中文，`init-db.ps1` 已改用 `cmd /c ... < file.sql`。

---

## 4. 构建与启动后端

```powershell
$env:PATH="C:\Windows\System32;C:\Windows;C:\Windows\System32\WindowsPowerShell\v1.0;"+$env:PATH
$env:JAVA_HOME="D:\Software\JDK"
cd D:\AndroidProjects\SmartLearning_Integration\server-java

# 构建（离线模式，第一次需联网下载依赖）
.\mvnw.cmd -B -o clean package

# 部署 WAR 到项目专用 tomcat-base
.\scripts\deploy.ps1

# 启动
.\scripts\start.ps1
```

健康检查：

```powershell
Invoke-RestMethod http://127.0.0.1:8080/api/v1/health
Invoke-RestMethod http://127.0.0.1:8080/api/v1/health/db
```

停止：

```powershell
.\scripts\stop.ps1     # 若无此脚本：& "$env:CATALINA_HOME\bin\shutdown.bat" 或结束 java 进程
```

日志：`server-java\tomcat-base\logs\catalina.<日期>.log`

**改后端后的固定流程**：`mvnw.cmd package` → `deploy.ps1` → `start.ps1`，否则改动不生效（WAR 未替换）。

---

## 5. 构建与安装 Android 客户端

```powershell
$env:PATH="C:\Windows\System32;C:\Windows;"+$env:PATH
cd D:\AndroidProjects\SmartLearning_Integration

# 只查编译错误（快）
.\gradlew.bat --no-daemon -q compileDebugKotlin

# 完整打包
.\gradlew.bat --no-daemon -q assembleDebug
```

产物：`app\build\outputs\apk\debug\app-debug.apk`

启动模拟器并安装：

```powershell
$adb="D:\Software\AndrioSDK\platform-tools\adb.exe"
$emu="D:\Software\AndrioSDK\emulator\emulator.exe"

& $emu -avd Pixel_5 -no-snapshot-load
& $adb wait-for-device
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
& $adb shell am start -n com.zhixing.smartlearning/.MainActivity
```

模拟器（API 30）访问宿主机后端用 `10.0.2.2:8080`；项目内 `BuildConfig`/`StudentServiceLocator` 已按此配置。真机调试请改为电脑局域网 IP 并保证同网段。

**改客户端后的固定流程**：`assembleDebug` → `adb install -r` → 必要时 `adb shell am force-stop com.zhixing.smartlearning` 后重启，避免旧进程残留。

---

## 6. 演示账号

| 角色 | 账号 | 密码 |
| --- | --- | --- |
| 学生 | `demo_student` | `Student123456` |
| 教师 | `demo_teacher` | `Teacher123456` |

由 `database/seed.sql` 生成，仅用于本地演示。生产环境必须更换。

---

## 7. 快速自检清单

| 检查 | 命令/操作 | 期望 |
| --- | --- | --- |
| 后端存活 | `GET /api/v1/health` | 200 |
| 数据库连通 | `GET /api/v1/health/db` | 200 |
| 登录可用 | 用 `demo_teacher` 登录 | 返回 `access_token` |
| 教师工作台 | App 教师端首页 | 4 课程 / 1 学生 / 7 考试 |
| 学生首页 | App 学生端首页 | 待办、课程、公告非空 |
| 双端闭环 | 学生答题 → 教师批阅 → 学生看成绩 | 分数一致 |

---

## 8. 常见问题排查

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| `mvnw.cmd` 不是内部或外部命令 | PATH 缺 System32 | 执行第 1 节 PATH 修复 |
| 8080 被占用 | 已有 Tomcat 实例 | `netstat -ano \| findstr :8080` 查 PID 后结束，或改 `tomcat-base/conf/server.xml` |
| 启动报 `Communications link failure` | MySQL 未启动或账号无权限 | 检查服务、`application.properties` 的 URL/账号 |
| 接口返回 500 且日志有 SQL 错误 | 迁移未应用 | 重新 `init-db.ps1`，确认 V004 已执行 |
| 中文变 `?` | 客户端连接字符集 | 连接串加 `characterEncoding=utf8`，mysql 客户端加 `--default-character-set=utf8mb4` |
| 题库接口 500（`Unknown column 'enabled'`） | V004 未应用 | 执行 `init-db.ps1` |
| App 登录 401 | 用错字段 | 用 `identifier`，取 `access_token` |
| App 数据为空 | 模拟器访问不到宿主机 | 确认使用 `10.0.2.2:8080`，后端已监听 |
| 教师端显示“暂无数据” | 教师账号无课程 | 用 `demo_teacher`，或先建课并发布 |
| 批阅后学生看不到成绩 | 未发布成绩 | 勾选“保存后立即发布”或点“发布成绩” |

---

## 9. 关闭顺序

1. 关闭模拟器（`adb emu kill`）
2. 停止 Tomcat（`shutdown.bat` 或脚本）
3. 数据库服务可保留运行

---

## 10. 文档索引

| 文档 | 内容 |
| --- | --- |
| `SYSTEM_INTEGRATION_REPORT.md` | 集成范围、改造点、闭环证据、限制 |
| `SYSTEM_ACCEPTANCE.md` | 逐项验收结论、缺陷清单、清理脚本 |
| `API.md` | 全部接口、参数、错误码 |
| `DATABASE_DESIGN.md` | 表结构、关系、事务与索引 |
| `SYSTEM_TEST_REPORT.md` | 单测、接口、UI 测试结果 |
| `FINAL_ACCEPTANCE.md` | 本轮最终验收结论、缺陷修复、证据与限制 |
| `FINAL_TEST_REPORT.md` | 分层测试结果、判分专项、性能观察 |
| `DEMO_GUIDE.md` | 15 分钟演示脚本与话术 |
| `STARTUP_GUIDE.md` | 本文 |
| `EXAM_DEFENSE.md` | 答辩要点与问答 |
