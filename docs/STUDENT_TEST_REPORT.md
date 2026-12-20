# 学生端测试报告

测试日期：2026-12-17　环境：Windows / JDK 21 / Tomcat 9.0.115 / MySQL 8 / Android SDK
Android 模拟器：Pixel 5（API 36）　真机：未接入

## 1. 构建与自动化测试

### 1.1 Java 后端

```powershell
cd server-java
$env:Path = "$env:SystemRoot\System32\WindowsPowerShell\v1.0;" + $env:Path
.\mvnw.cmd test
```

结果：**63 项测试全部通过，0 失败、0 跳过**。

| 测试类 | 数量 | 覆盖内容 |
| --- | --- | --- |
| `ApiIntegrationTest` | 38 | 注册、密码/验证码登录、刷新轮换与重用检测、登出、重置密码、错误码 |
| `StudentBusinessApiTest`（新增） | 14 | 课程/订阅/推荐、进度覆盖率、取题安全、判分、越权、正式卷 40014、讨论权限、学情 |
| `ConfigValidationTest` 等 | 11 | 配置缺失 fail-fast、工具类等 |

### 1.2 Android

```powershell
.\gradlew.bat :app:clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

| 项 | 结果 |
| --- | --- |
| `assembleDebug` | BUILD SUCCESSFUL，APK：`app/build/outputs/apk/debug/app-debug.apk` |
| `testDebugUnitTest` | **59 项全部通过**（8 个测试套件） |
| `lintDebug` | 1 个错误：`ExpiredTargetSdkVersion`（课程要求保持 targetSdk=30）；其余 UnstableApi / ProduceState 等问题已修复 |

> Lint 的 targetSdk 错误属于任务书明确约束（Android 11/API 30 测试环境），未通过修改配置掩盖。

## 2. 真实环境联调（Tomcat + MySQL）

启动：

```powershell
cd server-java
.\scripts\run.ps1 -SkipTests
.\scripts\init-db.ps1
```

健康检查：

```powershell
curl.exe --noproxy "*" http://127.0.0.1:8080/api/v1/health
curl.exe --noproxy "*" http://127.0.0.1:8080/api/v1/health/db
```

均返回 200。

### 2.1 学生业务链路（demo_student）

| 操作 | 实际结果 |
| --- | --- |
| 密码登录 | 取得 access_token |
| 课程列表 | 4 门课程，中文正常 |
| 课程详情/章节 | 返回课时 |
| 订阅课程 | `subscribed` |
| 上报进度（0–90 秒） | `completed=true`，`watched_seconds=60`（时长 60 秒） |
| 重新读取进度 | `watched_seconds=60`、`position=60`（已落 MySQL） |
| 我的课程 | 1 门，进度正常 |
| 首页 | 1 条待办、3 条推荐、1 条公告 |
| 学情总览 | `study_minutes=1`、`active_days=1` |

### 2.2 在线考试完整链路

| 操作 | 实际结果 |
| --- | --- |
| 开始练习卷（5 题） | 返回 attempt、题目与截止时间；题目不含答案解析 |
| 保存 5 题答案 | `saved=5` |
| 交卷 | `status=submitted`，`objective_score=40`，`total_score=null`（简答题待批） |
| 查询结果 | `score=40/100`，`result_released=true`，逐题 5 条 |
| 成绩记录 | 1 条 |
| 重复交卷 | HTTP 409（`40905`） |
| 错题 | 2 条 |
| 正式卷交卷后查结果 | HTTP 400（`40014 正式考试成绩尚未发布`） |

### 2.3 数据库持久化

```sql
SELECT HEX(LEFT(title,4)) FROM courses;
SELECT COUNT(*) FROM learning_progress;
SELECT COUNT(*) FROM exam_attempts;
SELECT COUNT(*) FROM learning_watch_segments;
```

结果：课程标题为正确 UTF-8（如 `E9AB98...`），进度、答卷、观看区间均有真实记录。

### 2.4 模拟器运行

- `adb install -r app-debug.apk` 成功；
- 启动 `MainActivity` 进入引导页 → 登录页；
- 使用 `demo_student` 登录成功；
- 首页展示真实数据：今日学习 1 分钟、待完成 3 项、学习课程 2 门、继续学习、待办、公告；
- 进入课时页：标题、简介、资料、上次进度均来自服务端。

## 3. 测试中发现并修复的问题

| 问题 | 根因 | 修复 |
| --- | --- | --- |
| `seed.sql` 报 `option_key` 超长 | 列宽 VARCHAR(4)，参考答案键为 `ANSWER/REFERENCE` | V002 改为 VARCHAR(16)，并对已建表执行 `ALTER TABLE ... MODIFY` |
| 演示数据中文变 `?` | PowerShell 管道按本地代码页重编码 SQL 文件 | `init-db.ps1` 改用 `cmd /c ... < file.sql` 原样输入，并重建演示数据 |
| 首页问候显示 `????` | 登录时数据库中的 display_name 已损坏，会话缓存了该值 | 修复数据库后重新登录，显示正常 |
| Lint `UnsafeOptInUsageError` | media3 `PlayerView.resizeMode` 需要 opt-in | `PlayerSurface` 添加 `@androidx.annotation.OptIn(UnstableApi::class)` |
| Lint `ProduceStateDoesNotAssignValue` | `produceState` 写法触发误报 | `ProfileAvatar` 改为 `LaunchedEffect + mutableStateOf` |

## 4. 未通过 / 未验证项

| 项 | 状态 | 原因 |
| --- | --- | --- |
| 真实视频播放画面 | BLOCKED | 模拟器无外网，`commondatastorage.googleapis.com` 不可达；接口、进度上报已验证 |
| AI 真实回答 | BLOCKED | 未配置 AI Key；接口正确返回 50301 |
| 直播播放 | BLOCKED | 未部署 MediaMTX，无 `stream_url` 推流 |
| Android 11（API 30）镜像 | NOT VERIFIED | 本机仅有 API 36 模拟器；targetSdk=30 保持不变 |
| 跨电脑部署 | NOT VERIFIED | 需第二台电脑实际执行 `run.ps1` |

## 5. 结论

- 课程、订阅、进度、考试、成绩、错题、讨论、推荐、学情、个人中心、资产均为真实后端数据；
- 未发现伪造成功；失败场景（未订阅、重复交卷、成绩未发布、AI 未配置、视频无网络）均返回真实错误；
- 遗留项均为外部服务或环境限制，已在报告与验收清单中标注。
