# 知行课堂（SmartLearning）

> ⚠️ 本文档是**早期历史快照**，已过时。当前实现与后端地址配置请以根目录 `README.md` 为准。

在线学习平台客户端。技术栈：Kotlin + Jetpack Compose（Android）+ FastAPI（服务端，成员 B 负责）。

当前完成：**注册模块 UI**（身份选择 / 学生注册 / 教师注册），使用 NavHost 管理页面跳转。
本阶段只做 UI 与导航，**不包含表单校验、登录态和网络请求**。

## 技术栈与版本

| 项目 | 版本 |
| --- | --- |
| Kotlin | 2.0.21 |
| AGP | 8.7.3 |
| Gradle | 8.9 |
| Compose BOM | 2024.12.01（Material 3） |
| Navigation Compose | 2.8.5 |
| minSdk / targetSdk | 30 / 30（Android 11） |
| compileSdk | 35 |
| JDK | 17 及以上（推荐 Android Studio 自带 JBR 21） |

包名 / namespace：`com.zhixing.smartlearning`

## 运行方式

1. 用 Android Studio 打开项目根目录，等待 Gradle Sync 完成。
2. 确保已安装 Android SDK Platform 35 与 Build-Tools 34.0.0。
3. 运行 `app` 模块，设备或模拟器需为 Android 11（API 30）及以上。

> `local.properties` 已被 `.gitignore` 忽略，请勿提交本机 SDK 路径。
>
> 命令行构建（如 `./gradlew assembleDebug`）需先把 `JAVA_HOME` 指向 JDK 17 及以上；Android Studio 会自动使用内置的 JBR。
>
> 为适配国内网络，`gradle/wrapper/gradle-wrapper.properties` 中的 Gradle 下载地址使用腾讯云镜像；
> 海外环境可改回 `https://services.gradle.org/distributions/gradle-8.9-bin.zip`。

## 页面与路由

| 页面 | 路由常量 | 实现文件 |
| --- | --- | --- |
| 身份选择页 | `identity_select` | `ui/screens/IdentitySelectScreen.kt` |
| 学生注册页 | `student_register` | `ui/screens/StudentRegisterScreen.kt` |
| 教师注册页 | `teacher_register` | `ui/screens/TeacherRegisterScreen.kt` |

- 路由常量统一定义在 `navigation/AuthDestination.kt`。
- 导航图在 `navigation/AppNavHost.kt`，使用 `NavHost` + `composable` 管理跳转。
- 学生 / 教师注册页相互切换时会清理返回栈中的旧注册页，按返回键回到身份选择页。

## 公共组件（`ui/components`）

页面不要直接使用 Material 3 默认控件，统一调用以下公共组件，后续改样式只改组件文件。

| 组件 | 说明 |
| --- | --- |
| `ZhxPrimaryButton` | 浅蓝圆角主按钮，统一高度与配色 |
| `ZhxOutlinedTextField` | 圆角描边输入框，聚焦时高亮主题蓝 |
| `ZhxPasswordField` | 密码输入框，内置显示 / 隐藏密码按钮 |
| `ZhxIdentityCard` | 身份选择卡片：大圆角、浅阴影、圆形图标 |
| `ZhxUserAvatar` | 圆形头像占位（浅蓝底 + 图标），后续可替换为 avatar_url 网络头像 |
| `ZhxRegisterHeader` | 注册页顶部：头像 + 标题 + 副标题 |
| `ZhxRoleSwitchHint` | 底部身份切换提示（「你是教师吗？点击此处」） |
| `ZhxDecorativeBackground` | 白色背景 + 柔和蓝色装饰色块 |

颜色、字体、圆角统一在 `ui/theme/` 中定义（`Color.kt`、`Type.kt`、`Shape.kt`、`Theme.kt`）。

## 数据模型：User（供成员 B 对接）

Kotlin 定义：`data/model/User.kt`

| 字段（数据库 / JSON） | 建议类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT / int64 | 主键，由服务端生成 |
| `username` | VARCHAR，唯一 | 登录账号 |
| `password_hash` | VARCHAR | 服务端哈希后的密码（Argon2 / bcrypt），客户端不保存、不返回给客户端 |
| `display_name` | VARCHAR | 展示名；注册时未单独填写，建议服务端默认取 `username` |
| `role` | VARCHAR | 取值 `"student"` / `"teacher"`，与 `UserRole.wireValue` 一致 |
| `email` | VARCHAR，可空 | 可选，当前注册 UI 未采集 |
| `avatar_url` | VARCHAR，可空 | 可选，当前注册 UI 未采集 |

Kotlin 与后端命名映射：`passwordHash ↔ password_hash`、`displayName ↔ display_name`、`avatarUrl ↔ avatar_url`，其余字段同名。

### 字段变更登记（重要）

本次注册 UI **未在给定字段之外新增任何字段**。
后续若新增字段（例如 `created_at`、`updated_at`、`status` 等），请在此处补充说明，方便成员 B 同步数据库表结构与接口。

## 注册接口约定（建议，前端暂未接入）

```
POST /api/auth/register
Content-Type: application/json

{
  "username": "xxx",
  "password": "明文密码",   // 仅经 HTTPS 传输，服务端哈希后存 password_hash
  "role": "student"          // "student" | "teacher"
}
```

- 建议返回不含 `password_hash` 的用户信息（或直接返回登录 token）。
- 前端当前未发送任何请求；接入时替换 `AppNavHost.kt` 中 `onRegisterClick = {}` 的空实现即可。
