# 知行课堂 SmartLearning（Android 客户端）

基于 Kotlin + Jetpack Compose 的在线学习平台 Android 客户端，本阶段实现**公共认证模块**（注册 / 登录 / 找回密码 / 会话管理）。

后端为 **Java Servlet + Tomcat + MySQL**（`D:\AndroidProjects\SmartLearning\server-java`），
接口契约见其后端 `docs/API.md`。

## 技术栈与版本

| 项目 | 版本 |
| --- | --- |
| Kotlin | 2.0.21 |
| AGP | 8.7.3 |
| Gradle | 8.9（Wrapper 已提交） |
| Compose BOM | 2024.12.01（Material 3） |
| Navigation Compose | 2.8.5 |
| Retrofit / OkHttp / Gson | 2.11.0 / 4.12.0 / 2.10.1 |
| minSdk / targetSdk | 30 / 30（Android 11） |
| compileSdk | 35 |

包名 / namespace：`com.zhixing.smartlearning`

## 后端地址配置（重要）

后端 Base URL **只在 `app/build.gradle.kts` 的 `API_BASE_URL` 一处配置**，不要在其它文件重复硬编码。

| 场景 | 地址 | 切换方式 |
| --- | --- | --- |
| 模拟器（与后端同机） | `http://10.0.2.2:8080/`（默认） | 无需改动 |
| 真机（同一 Wi-Fi，连队友电脑后端） | `http://<电脑局域网 IP>:8080/` | 见下 |

切换共享联调模式（真机连同一后端）时，无需修改业务代码，构建时覆盖：

```powershell
# Windows PowerShell（在项目根目录）
.\gradlew.bat assembleDebug -PapiBaseUrl=http://192.168.1.100:8080/
```

或在 `gradle.properties` 中新增一行 `apiBaseUrl=http://192.168.1.100:8080/`。

> 切换后端后，本地已保存的旧 Token 会在下次启动时被自动丢弃（会话与后端地址绑定），
> 需要重新登录，不会把上一个服务器的令牌错误发送到新服务器。

## 构建 / 测试 / 运行

```powershell
.\gradlew.bat clean assembleDebug        # 编译 Debug APK
.\gradlew.bat testDebugUnitTest          # 运行单元测试
```

- APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。
- 用 Android Studio 打开项目根目录，等待 Gradle Sync 完成后直接 Run `app`。
- 设备 / 模拟器需为 Android 11（API 30）及以上。

## 跨电脑运行说明

- `local.properties`（本机 SDK 路径）已被 `.gitignore` 忽略，队友需用自己电脑上的 Android Studio 自动生成。
- Gradle Wrapper 已提交（`gradlew` / `gradlew.bat` / `gradle/wrapper/`），无需预装 Gradle。
- Gradle 分发地址使用腾讯云镜像（`gradle/wrapper/gradle-wrapper.properties`），海外可改回官方源。
- 依赖版本统一在 `gradle/libs.versions.toml`，请勿在 `build.gradle.kts` 内散落版本号。

## 目录结构（数据层）

```
app/src/main/java/com/zhixing/smartlearning/
├── data/auth/        认证仓库抽象、服务定位器、DTO / 远程实现 / 错误映射
├── data/model/       AuthSession、PublicUser、UserRole
├── data/network/     Retrofit + OkHttp 工厂、鉴权拦截器
├── data/session/     会话管理（Android Keystore 加密落盘）
├── navigation/       导航图与路由常量
└── ui/               页面（screens）、组件（components）、主题（theme）、状态（auth）
```

## 安全约定

- 密码、验证码绝不落盘、不打日志；Token 用 Android Keystore（AES-256/GCM）加密后写入 SharedPreferences。
- 客户端角色以服务端返回的 `role` 为准，不信任本地选择。
- Debug 构建允许明文 HTTP 仅用于本地联调；Release 不放开明文通信。
