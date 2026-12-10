# SmartLearning 知行课堂

知行课堂——基于 Kotlin 和 Jetpack Compose 的 Android 在线学习平台。

## 目录结构

```text
SmartLearning/
├─ android/                      Android 客户端源码
├─ server/                       原 Python FastAPI 后端（保留作备份，联调通过后归档）
├─ server-java/                  当前 Java Servlet + JDBC + MySQL 后端
├─ docs/                         项目级文档
└─ README.md
```

## 后端一键启动（Windows）

```text
双击 server-java\run-backend.bat
```

或在 PowerShell 中：

```powershell
cd server-java
.\scripts\run.ps1
```

脚本会自动检查 JDK / Tomcat / MySQL、按需构建并部署 WAR、启动项目专用 Tomcat，
最后输出本机与 Android 模拟器访问地址：

- 本机：`http://127.0.0.1:8080/`
- Android 模拟器：`http://10.0.2.2:8080/`

详细说明见 [server-java/README.md](server-java/README.md) 与
[server-java/docs/DEPLOYMENT.md](server-java/docs/DEPLOYMENT.md)。

## 停止后端

```powershell
cd server-java
.\scripts\stop.ps1
```
