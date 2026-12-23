# 知行课堂 SmartLearning 最终功能验收报告（第四阶段）

- 验收日期：2026-12-23
- 验收对象：`integration/full-system-local` 分支工作区（HEAD `ba5d8b2` + 学情页改造改动）
- 版本：Android `1.2.1`（versionCode 5）、后端 `smartlearning.war`、server-live `1.0.0`
- 验收方式：以真实运行结果为唯一依据（真实构建产物、真实 HTTP 接口、真实 MySQL 数据、真实文件存储、Release APK 在模拟器上实际安装运行）
- 状态口径：**PASS / FAIL / NOT VERIFIED / BLOCKED**，不使用“基本完成”“理论可用”等表述

---

## 1. 验收环境

| 项目 | 实际环境 |
|---|---|
| 操作系统 | Windows（LAPTOP-0LNE0IRG），16 GB 内存 |
| JDK | `D:\Software\JDK` |
| Android 构建 | Gradle 8.9 + AGP，`compileSdk 35 / minSdk 30 / targetSdk 30` |
| Android 运行环境 | 模拟器 `Medium_Phone_API_36.1`，Android 16（API 36），1080×2400，x86_64 |
| 真机 | **无**（本机无实体 Android 设备，真机验收未完成，见 §7） |
| 后端 | Tomcat 9.0.115（`server-java\tomcat-base`），HTTP 8080 |
| 数据库 | MySQL 8.4.8，库 `smartlearning`，账号 `smartlearning_app` |
| 直播服务 | Spring Boot 3.3.5（server-live），HTTP 8081，Zego Token04 |
| AI 服务 | DeepSeek（`api.deepseek.com`，model `deepseek-flash`） |
| SMTP | `smtp.qq.com:465`（真实授权码，未入库、未入 APK） |

服务健康（部署后实测）：

- `GET /api/v1/health` → `200 {"code":0,"data":{"status":"ok","service":"SmartLearning API"}}`
- `GET /api/v1/health/db` → `200 {"database":"ok"}`
- `GET /api/v1/live/health` → `200 {"service":"SmartLearning Live API","status":"ok"}`

---

## 2. 全量自动化测试结果

| 项目 | 命令 | 结果 | 状态 |
|---|---|---|---|
| Android Debug 构建 | `.\gradlew.bat --offline clean assembleDebug` | BUILD SUCCESSFUL，产出 `app-debug.apk`（159,375,662 B） | PASS |
| Android 单元测试 | `.\gradlew.bat --offline testDebugUnitTest` | 8 个测试类 / **59 个用例 / 0 失败 / 0 错误**，3m42s | PASS |
| Android Lint | `.\gradlew.bat --offline lintDebug` | **0 errors, 18 warnings**（`lint-results-debug.html`） | PASS |
| 后端构建与测试 | `.\mvnw.cmd -o clean package` | **63 个用例 / 0 失败**，BUILD SUCCESS，产出 `smartlearning.war` | PASS |
| server-live 构建与测试 | `.\mvnw.cmd -o clean package` | 1 个用例（ZegoToken04ServiceTest）通过，产出 jar | PASS |

### 2.1 本轮修复的真实缺陷（非删测试、非关检查）

1. **`DynamicBaseUrlInterceptor` 无条件改写请求 host**
   `ApiClientFactory` 的拦截器把任何请求的 host/port 改写成 `ServerConfig.apiBaseUrl`，导致 `RemoteAuthRepositoryTest` 的 MockWebServer 被劫持、`takeRequest()` 永久阻塞（测试挂起 40+ 分钟）。修复：拦截器只在“用构建期默认地址创建的客户端”上生效，显式传入 baseUrl 的客户端原样放行。修复后 `RemoteAuthRepositoryTest` 15 个用例全绿，全量 59 个用例通过。
   该缺陷同时是真实设计缺陷：任何自定义 baseUrl 都会被全局配置覆盖。
2. **`UploadUi.kt` 使用 Media3 `UnstableApi` 未声明 opt-in**
   Lint 报 4 个 `UnsafeOptInUsageError`。修复：为 `VideoPreviewDialog` 增加 `@androidx.annotation.OptIn(UnstableApi::class)`。修复后 lint 0 error（18 条 warning 保留，均为 Compose 参数顺序、`getIdentifier` 反射、明文 HTTP 等工程建议，不影响功能）。

### 2.2 Lint 遗留说明

- 18 条 warning 中 `InsecureBaseConfiguration`（允许明文 HTTP）为局域网课程设计环境的**有意配置**，不关闭、不隐藏，在交付说明中明确风险与适用条件。
- 未擅自升级 `targetSdk`，保持 Android 11（API 30）目标版本，未因 Lint 改动技术栈。
- Lint 曾两次因本机内存不足（JVM `Out of Memory (arena.cpp)`）中断；最终在关闭模拟器、单独串行执行后完成，结果真实有效。

---

## 3. 重新部署与资源完整性

| 检查项 | 结果 | 状态 |
|---|---|---|
| 部署前媒体快照 | `tomcat-base` 下 28 个媒体文件全量 SHA256 存于 `_content/media-before-redeploy.sha256` | PASS |
| 重新部署 | `server-java\scripts\run.ps1 -SkipTests -ForceRestart`：JDK/Tomcat/MySQL/配置项/业务表自检 → 停旧实例 → 部署新 WAR → 启动 → DB 校验 | PASS |
| 部署后媒体 | videos 11 个（23,634,731 B）、resources 10 个（366,572 B）、covers 8 个（429,758 B，另加 course 25 封面） | PASS |
| SHA256 逐文件比对 | 28 个文件全部一致，输出 `MEDIA IDENTICAL` | PASS |
| 服务是否为新代码 | 部署后重新登录并调用新接口（签到 `/teacher/checkins`、`/checkins/{id}/checkin` 等本阶段新增接口）均 200；未出现旧版 404 | PASS |
| 端口 | 8080（主后端）、8055（shutdown）、8081（直播）、3306（MySQL，仅本机） | PASS |
| 文件资源目录 | `tomcat-base\videos\{courseId}\`、`resources\{id}.{ext}`、`covers\course_{id}.{ext}`，公开封面走 `GET /api/v1/covers/{id}` | PASS |

---

## 4. 九大业务场景验收

> 说明：“Android 实际操作”一列，凡标注“Release APK 实测”的，均指最终签名包在模拟器上的真实点击操作；未逐项点击的，如实标注。

### 场景一 注册与登录

| 功能 | 课程设计要求 | Android 实际操作 | 后端真实接口 | 存储验证 | 师生联动 | 异常测试 | 真机 | 证据 | 状态 |
|---|---|---|---|---|---|---|---|---|---|
| 密码登录（学生/教师） | 双角色登录 | Release APK 实测：学生 `demo_student`、教师 `demo_teacher` 均登录成功并进入各自首页/工作台 | `POST /api/v1/auth/login/password` → 扁平 `access_token`；`GET /auth/me` | `users` 表密码哈希校验通过；会话令牌可访问受保护接口 | 两角色首页数据均来自各自接口 | 错误密码返回 401 | 未测 | `40i-afterlogin.png`、`52-teacher-home.png` | PASS |
| 邮箱验证码登录 | 验证码登录 | 未实测成功路径 | `POST /auth/email-codes` 返回 `expires_in/resend_after`；错误验证码 → `400 验证码错误` | `email_verification_codes` 仅存哈希，无法反查 | — | 错误码、频率限制路径已测 | 未测 | 接口响应记录 | NOT VERIFIED |
| 注册（学生/教师） | 注册后可用 | 未实测（无法读取真实邮箱收件箱完成验证码校验） | `POST /auth/register`、发码接口可调用 | 未产生新用户 | — | 发码与错误码拒绝已验证 | 未测 | 接口记录 | NOT VERIFIED |
| 找回密码 | 找回密码 | 未实测（同上，依赖邮箱） | 接口存在并可请求发码 | 未改密 | — | — | 未测 | — | NOT VERIFIED |
| 退出登录 | 退出 | Release APK 实测：设置 → 退出登录 → 确认弹窗 → 回到登录页 | `POST /auth/logout` | 旧令牌随后访问返回 401 | — | 二次确认防误触 | 未测 | `51b-logout-confirm.png` | PASS |
| 会话恢复 | 重启保持登录 | Release APK 实测：`am force-stop` 后重启，直接进入已登录首页，无需重新登录 | `GET /auth/me` | 令牌持久化于本地会话存储 | — | — | 未测 | `45-relaunch-home.png`、`54-release-final-launch.png` | PASS |

### 场景二 课程创建与发布

| 功能 | 设计要求 | Android 操作 | 后端接口 | 存储验证 | 师生联动 | 异常 | 真机 | 证据 | 状态 |
|---|---|---|---|---|---|---|---|---|---|
| 创建课程 | 教师建课 | 教师端课程列表可见新建课程「Kotlin 协程与异步编程」 | `POST /teacher/courses` → `{"id":25}` | `courses` 新增 id=25，teacher_id=3 | 学生端课程列表可见 | 未登录/学生调用 → 403 | 未测 | `53-teacher-course-detail.png` | PASS |
| 上传封面 | 封面上传 | 封面在列表与详情正常显示 | `POST /teacher/courses/25/cover` → `/api/v1/covers/25?v=...` | `covers/25.*` 落盘，公开接口可访问 | 学生端同一封面 | 非图片格式拒绝 | 未测 | 封面接口 200 | PASS |
| 章节/课时 | 章节课时管理 | 章节管理页展示 3 章 3 课时，支持上移/下移/编辑/删除 | `POST /teacher/courses/25/chapters`、`POST /teacher/chapters/{id}/lessons` | `course_chapters` 57/58/59、`course_lessons` 39/40/41 | 学生端章节列表一致 | 空标题拒绝 | 未测 | `53-teacher-course-detail.png` | PASS |
| 上传真实视频 | 教师上传视频 | 教师端显示“1 分钟 · 已有视频”，可预览、换视频 | `POST /teacher/lessons/39/videos/upload` → video id 16 | `videos` id=16，文件 314,894 B，`videos/25/<uuid>.mp4` | 学生端可播放同一视频 | 伪装 mp4 → 400「仅支持 mp4 格式的视频文件」；300 MB → 400 超限 | 未测 | `55-teacher-video-preview-release.png` | PASS |
| 上传真实课件 | 课件上传 | 课时详情“配套资料”显示「协程基础讲义」 | `POST /teacher/resources/upload` → resource id 87 | `resources/87.pdf` 51,520 B | 学生端可下载预览 | `.exe` → 400「不支持的文件类型：EXE」 | 未测 | `49-release-pdf.png` | PASS |
| 发布课程 | 发布后可查 | 详情页显示“已发布” | `POST /teacher/courses/25/publish` | `courses.status=published` | 学生 `GET /courses/25` 可见并可订阅 | 未发布课程学生不可见 | 未测 | 接口返回 published | PASS |
| 学生订阅 | 选课 | 学生端课程可进入学习 | `POST /courses/25/enroll` | `course_enrollments` 新增 | 教师端 dashboard `student_count` 随之变化 | 重复订阅幂等 | 未测 | — | PASS |

### 场景三 视频学习

| 功能 | 设计要求 | Android 操作 | 后端接口 | 存储验证 | 师生联动 | 异常 | 真机 | 证据 | 状态 |
|---|---|---|---|---|---|---|---|---|---|
| 播放教师上传视频 | 真实播放 | Release APK 实测：进入课时页首帧即教师上传视频内容，点击起播后进度 00:03 → 00:35 真实推进 | `GET /videos/16/stream`（支持 Range） | 文件来自 `tomcat-base\videos\25\`，非本地占位 | 教师端同一文件预览一致 | 无 token → 401 | 未测 | `42f-playing.png`、`43-aftertap-center.png` | PASS |
| 暂停/继续 | 播放控制 | 实测暂停后进度停止、图标切换 | 同上传送 | — | — | — | 未测 | `43-aftertap-center.png` | PASS |
| 拖动进度 | 进度条 | 实测点进度条中部后跳到 00:03 并继续播放 | `POST /lessons/39/progress` | `learning_progress.position_seconds` 落库 | 教师学情可读 | 上报位置超时长被服务端钳制到时长 | 未测 | `43-seekmid.png` | PASS |
| 倍速 / 全屏 | 倍速、全屏 | 控件可见（1.0×、全屏按钮），**本轮未逐一点击验证** | — | — | — | — | 未测 | 页面截图 | NOT VERIFIED |
| 退出重进断点续播 | 断点续播 | Release APK 实测：退出应用重进，课时页显示“上次学习到 00:42”，播放器定位 00:41/00:42 | `GET /progress` | `learning_progress.position_seconds=42` | — | — | 未测 | `46-resume.png` | PASS |
| 完成课时 | 完成判定 | 连续看完才计入；本轮跳跃观看导致 `watched_seconds=29 < 90%`，`completed` 保持 0（服务端规则：覆盖时长 ≥ 时长×比例） | `POST /lessons/39/progress`（segments 上报） | `learning_progress` 实测写入 42 / 29 / 0 | 教师端学情按真实覆盖计算 | 重复提交同一区间不重复计时 | 未测 | `learning_progress` 查询结果 | PASS（判定规则符合设计；**未用真实完整观看跑出 completed=1**，见 §8） |
| 教师查看学习进度 | 学情同步 | 教师工作台 `本周学习 54 次`、待批阅 6 与库一致 | `GET /teacher/dashboard` | SQL 核对：课程 16、学生 1、待批阅 6、进行中考试 5，全部一致 | 师生数据同源 | — | 未测 | `54-release-final-launch.png` | PASS |

### 场景四 课件与资料

| 功能 | 设计要求 | Android 操作 | 后端接口 | 存储验证 | 异常 | 证据 | 状态 |
|---|---|---|---|---|---|---|---|
| PDF 应用内预览 | 打开 PDF | Release APK 实测：「协程基础讲义」打开为应用内分页预览，第 1/5 页，可放大/缩小/翻页 | `GET /resources/87/download` | 下载文件 51,520 B，与源文件 SHA256 一致（`543859f5…`） | 未登录 → 401 | `49-release-pdf.png` | PASS |
| PPTX / DOCX / 图片 | 多格式课件 | 课时资料列表可见「课程讲义（PDF）」「课堂课件（PPTX）」「实验指导（DOCX）」；Office 文件走系统外部应用打开（第三阶段截图验证） | 同上 | `resources` 表 10 个文件，类型 PDF/PPTX/DOCX/PNG | 不支持的扩展名被拒 | `07-office-open.png`、`37-teacher-lesson-materials.png` | PASS（Office 依赖外部应用，属已知设计） |
| 下载与信息展示 | 查看文件信息、下载 | 下载校验接口实测 200，字节数一致 | `GET /resources/{id}/download` | SHA256 比对一致 | 不存在资源 → 404「资料不存在」 | `accept_result_files.json` | PASS |

### 场景五 考试与成绩

| 功能 | 设计要求 | Android 操作 | 后端接口 | 存储验证 | 师生联动 | 异常 | 证据 | 状态 |
|---|---|---|---|---|---|---|---|---|
| 五种题型建卷 | 单选/多选/判断/填空/简答 | 题库与试卷管理页可用（旧样式，功能完整） | 考试 29 共 5 题（120 单选 10 分、121 多选 15、122 判断 10、123 填空 15、124 简答 50） | `exam_questions` / `question_options(option_key='ANSWER')` | — | — | DB 查询 | PASS |
| 学生作答与提交 | 在线作答 | 学生端答题页、答题卡、提交确认可用（第三阶段截图） | `POST /exams/29/start`（attempt 20）→ `PUT /exam-attempts/20/answers`（5 题）→ `POST /exam-attempts/20/submit` | `exam_answers` 5 条 | 教师端出现待批阅 | 重复交卷 → 409「答卷已提交，请勿重复交卷」 | `11-exam-answering.png`、`15-submit-confirm.png` | PASS |
| 自动判分 | 客观题自动判 | — | submit 返回 `objective_score=50, graded=false` | 客观分 50 = 10+15+10+15 正确 | — | 未作答题目按 0 计 | 接口返回 | PASS |
| 教师人工批阅 | 主观题批阅 | 教师端批阅页可录入分数（旧样式） | `GET /teacher/attempts/20` → `POST /teacher/attempts/20/grade`（124 题 38 分，`release_result=true`） | `exam_attempts.subjective_score=38`、`graded=1` | 学生端立即可见 | 越权批阅他人课程 → 403 | `28-teacher-grading.png`、`30-teacher-grade-saved.png` | PASS |
| 成绩与错题 | 成绩发布、错题查看 | 学生成绩中心、错题本可用 | `GET /exam-attempts/20/result` → `score 88, objective 50, subjective 38, graded true, result_released true`，逐题含 `my_answer/correct_answer/analysis/my_score` | 总分 88 = 50 + 38，计算正确 | 教师学情平均分随之变化 | 未发布成绩前学生不可见 | `33-student-wrong.png`、`34-student-result.png` | PASS |

> 命名提示：result 接口中的 `total_score` 表示**试卷满分 100**，实际得分字段是 `score`，易误解，已列为待改项（P2）。

### 场景六 课程互动

| 功能 | 设计要求 | Android 操作 | 后端接口 | 存储验证 | 师生联动 | 异常 | 证据 | 状态 |
|---|---|---|---|---|---|---|---|---|
| 公告 | 教师发布、学生查看 | 学生首页“最新公告”显示「协程单元学习安排」（12 月 22 日） | `POST /teacher/announcements`（courseId 25）→ id 18；学生 `GET /announcements?course_id=25` 共 16 条含该条 | `announcements` 新增 | 教师发布即学生可见 | 空标题拒绝 | `54-release-final-launch.png` | PASS |
| 签到 | 发起、签到、记录 | 学生签到列表可见 3 条签到 | `POST /teacher/checkins`（须 `course_id`/`duration_minutes` 蛇形命名）→ id 3；`POST /checkins/3/checkin`；教师 `GET /teacher/checkins/3` 显示 `checked_count 1 / total 1` | `checkin_sessions`、`checkin_records` | 签到后教师端计数实时变化 | camelCase 参数 → 400「请选择课程」（契约不稳定，P2） | 接口记录 | PASS |
| 讨论 | 发帖、回复、管理 | 讨论列表/详情页可用 | `POST /discussions`（须 `course_id`）→ id 6；教师 `POST /discussions/6/replies?course_id=25`；学生 `GET /discussions/6/replies?course_id=25` 可见 1 条 | `discussions`、`discussion_replies` | 师生互相可见 | `GET /discussions/6` 不含 replies（仅 reply_count），需单独取回复 | 接口记录 | PASS |

### 场景七 学情与个性化

| 功能 | 设计要求 | Android 操作 | 后端接口 | 数据核对 | 状态 |
|---|---|---|---|---|---|
| 学生学习画像 | 画像 | 学生端“学情”页可进入（旧样式） | `GET /analytics/overview` | `study_minutes 4、active_days 3、tasks 5/5、average_score 62`，`daily_durations` 7 天，`course_progress` 含课程 25（0%）与课程 17（28%） | PASS |
| 教师学情统计 | 统计正确 | 教师工作台指标 | `GET /teacher/dashboard` | 与 SQL 完全一致：课程 16、学生 9、待批阅 6、进行中考试 5（v1.2.0 补入 8 名学员后由 1 变 9） | PASS |
| 学习时长/完成率 | 真实统计 | — | 同上 | 由 `learning_progress` 真实记录累计，非写死 | PASS |
| 学生名单 | 名单 | 教师端「学生学习情况」页 | `GET /teacher/students` | v1.2.0 按学生去重为 9 名学员；原按选课记录铺开时的 14 条同名记录已修正（详见第 12 节） | PASS |
| 个性化推荐 | 推荐 | 学生首页“继续学习/学习待办” | 推荐接口 | 推荐项指向真实未完成课时（课程 25 的课时 39） | PASS |
| 成绩趋势 | 趋势 | 学情页图表（旧样式） | `analytics` 内 `average_score`、`daily_durations` | 与答卷数据一致 | PASS |

### 场景八 实时直播

| 功能 | 设计要求 | 实际操作 | 结果 | 状态 |
|---|---|---|---|---|
| 直播服务 | 可用 | 8081 健康检查 | `200 {"status":"ok"}` | PASS |
| 创建直播/房间 | 教师开播 | 通过接口创建直播记录，教师端“直播管理”可见 | 记录创建成功 | PASS（仅记录层） |
| 真实音视频推拉流 | 学生真实观看 | **本机只有一台模拟器，无第二台设备/真机** | 未执行 | NOT VERIFIED |
| 聊天 | 直播聊天 | 未执行（依赖双端在线） | — | NOT VERIFIED |
| 连麦申请与双向音视频 | 连麦 | 未执行 | — | NOT VERIFIED |
| 结束直播 | 结束态 | 未执行 | — | NOT VERIFIED |

> 明确结论：**不能凭“直播记录创建成功”认定直播通过**。双端实时音视频与连麦在真机/双设备环境下尚未验收。
>
> 另：`live_room`（旧 Zego 房间栈）与 `live_sessions`（工作台/学生端）双轨并存，库中仍有 1 条 12-21 的 `status=1` 陈旧“直播中”记录，未清理（需产品口径确认）。

### 场景九 AI 助教

| 功能 | 设计要求 | 实际操作 | 结果 | 状态 |
|---|---|---|---|---|
| 单轮问答 | 课程上下文 | `POST /ai/chat`（course_id 25） | 返回 181 字，`conversation_id=7`，内容贴合协程课程 | PASS |
| 多轮对话 | 记忆上下文 | 携带 conversation_id 第二轮 | 返回 551 字，延续上一轮上下文 | PASS |
| 错题分析 | 真实解析 | `GET /ai/wrong-questions/{question_id}/analysis` | 返回 378 字 Markdown 解析 | PASS |
| 真实模型调用 | 非 Mock | 服务端配置 DeepSeek，响应延迟与内容特征符合真实调用 | 是 | PASS |
| 额度不足/模型错误/网络异常提示 | 异常提示 | 未构造真实额度耗尽与断网场景 | 未执行 | NOT VERIFIED |

---

## 5. 逐页面巡检结论

已巡检范围：学生端（首页、课程列表/筛选、课程详情、课时视频、PDF 预览、Office 打开、学习页、考试列表/详情/答题/答题卡/提交、成绩、错题、我的、学情、AI 助教）、教师端（工作台、课程列表/搜索、章节与课时管理、视频上传与预览、资料管理、题库、考试、批阅、学情、直播、公告、签到、讨论）、登录注册与设置。

| 检查项 | 结论 |
|---|---|
| 无效按钮 / 无功能菜单 | 未发现点击无响应的主流程按钮；教师端二级页面（题库/考试/学情/公告/签到/讨论/直播）仍为旧 Material3 样式，功能可用但未按新设计规范重构 |
| Mock Repository / 假数据 | 主业务路径无 Mock；课程、课时、视频、课件、考试、成绩、公告、签到、讨论、学情均来自真实接口与 MySQL |
| 假上传 / 假下载 | 上传走真实 multipart 落盘，下载走真实文件流；SHA256 比对一致 |
| 无法打开的课件 / 无法播放的视频 | 未发现；Office 文件依赖系统外部应用（设计如此） |
| 页面崩溃 | 本轮未出现崩溃（`logcat -b crash` 为空） |
| 键盘遮挡 / 页面溢出 / 无法滚动 | 登录页键盘弹出时表单可滚动；未发现溢出 |
| 错误导航 | 未发现；返回栈行为正常 |
| 统计数据错误 | 教师工作台、学情与 SQL 逐项核对一致 |
| 账号数据串号 | 学生/教师切换后数据隔离正确 |
| 权限漏洞 | 学生访问教师接口 403、伪造令牌 401、未登录 401；**教师访问学生接口 `/my/courses` 返回 200 空列表**（无数据泄露，但角色隔离偏松，P2） |

---

## 6. 异常与稳定性

| 场景 | 实测结果 | 状态 |
|---|---|---|
| 权限隔离（学生调教师接口） | 403 | PASS |
| 伪造 / 过期令牌 | 401 | PASS |
| 未登录访问课程目录 | 401 | PASS |
| 学生访问他人课程资源 | 403 / 404（按资源归属判定） | PASS |
| 上传伪装 mp4 | 400「仅支持 mp4 格式的视频文件」 | PASS |
| 上传可执行文件作课件 | 400「不支持的文件类型：EXE」 | PASS |
| 超大文件（300 MB） | 400「上传内容超出大小限制」 | PASS |
| 不存在的资源 / 课程 | 404「资料不存在」/「课程不存在或未发布」 | PASS |
| 重复交卷 | 409「答卷已提交，请勿重复交卷」 | PASS |
| App 强杀重启 | 会话保持、进度保持 | PASS |
| 后端停止时提示 | **本轮未单独执行**（未停服验证客户端错误提示文案） | NOT VERIFIED |
| 断网 / 上传中断 / 下载中断 | **本轮未单独执行** | NOT VERIFIED |
| 会话过期 | 仅验证令牌失效返回 401，客户端自动跳登录未逐项验证 | NOT VERIFIED |
| 空数据 / 长文本 | 空态页面存在（资料空态、讨论空态）；长文本未见溢出 | PASS（部分） |
| 直播服务日志 / Tomcat 日志 | 已查看，无影响业务的未处理异常；直播双端未验证 | 部分 |

---

## 7. 真机与跨设备

| 项目 | 结果 | 状态 |
|---|---|---|
| 真实 Android 手机 | **本机无实体设备，全程使用模拟器（Android 16 / API 36）** | NOT VERIFIED |
| Android 11（API 30）实机 | 未执行 | NOT VERIFIED |
| APK 安装 / 启动 / 图标 | 模拟器上通过（桌面图标与名称“知行课堂”正常） | PASS（模拟器） |
| 屏幕适配 | 1080×2400 单分辨率验证，未做多分辨率 | 部分 |
| 服务器地址运行期配置 | 登录页“服务器设置”可改 API 与直播地址 | PASS |
| 局域网连接 | 脚本输出本机多个局域网地址，模拟器走 `10.0.2.2`；**未用第二台设备跨机验证** | NOT VERIFIED |
| 文件选择器 / 视频上传 / 播放 / PDF | 模拟器实测通过 | PASS（模拟器） |
| Office 文件打开 | 依赖系统外部应用，模拟器可拉起 | PASS（模拟器） |
| 摄像头 / 麦克风 / 直播 | 权限已声明，未做真实采集与推流验证 | NOT VERIFIED |
| 不向客户端开放 MySQL 端口 | 仅监听本机 3306，APK 内无数据库凭据 | PASS |

---

## 8. 最终签名 APK 核验（v1.2.1）

> v1.1.0（versionCode 3，SHA-256 `1689CFD3…545F4B`，92,973,454 B）为第四阶段产物；
> v1.2.0（versionCode 4）为学情页去重改造版；下表为补入课程维度统计后的最终交付版 v1.2.1，
> 交付副本 `deliver\SmartLearning_V1.2.1.apk`。

| 项目 | 结果 |
|---|---|
| 构建命令 | `.\gradlew.bat --offline --no-daemon assembleRelease`（R8 + shrinkResources） |
| 产物 | `app\build\outputs\apk\release\app-release.apk`，92,989,828 B |
| SHA-256 | `EE4771AAC1987D6AB176235D25E27BBC882A40AB94DC251AAEC9CC90D99E5986` |
| 签名校验 | `apksigner verify` → Verifies；v3 方案 true（v1/v2 false，与 minSdk 30 配置一致）；签名证书与 v1.1.0 相同，可直接覆盖升级 |
| 包名 / 版本 | `com.zhixing.smartlearning`，versionCode 5，versionName 1.2.1 |
| 应用名 | 知行课堂 |
| SDK | minSdk 30 / targetSdk 30 / compileSdk 35 |
| ABI | `arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64`（含 arm64-v8a） |
| 权限 | INTERNET、CAMERA、RECORD_AUDIO、MODIFY_AUDIO_SETTINGS、ACCESS_NETWORK_STATE |
| 服务端密钥 | 未打包（数据库密码、SMTP 授权码、JWT/OTP 密钥、AI Key、Zego 服务端密钥均在服务端配置，APK 内不含） |
| 安装实测 | `adb install -r` 覆盖升级成功（同签名、与 v1.2.0 证书一致），登录态保留；安装后 `adb pull` 回读设备 base.apk，SHA-256 与本地构建一致，确认设备运行的确是本次构建产物 |
| 运行实测 | 工作台「9 在读学生」→ 看学情 → 9 名学员、59% 平均完成率、72 分、7 人活跃；课程完成情况 15 门；点课程即按该课重算（Android 5 人 / 46% / 均分 72 / 4 人活跃，成绩分布 4 人）；无成绩课程显示紧凑空态；按成绩排序、课程筛选、学生详情弹窗逐项验证通过（截图 64–68、72–77） |
| 局域网 HTTP 风险 | 明文 HTTP 仅用于课程设计受控教学网环境；未关闭 HTTPS 证书校验逻辑，正式部署应改为 HTTPS |

---

## 9. 前三阶段遗留问题关闭情况

| 编号 | 问题 | 本阶段结论 |
|---|---|---|
| P1-1 | 视频时长探测与完成判定 | 已关闭：`Mp4Probe` 服务端探测时长；完成判定按覆盖时长比例（`covered ≥ duration×ratio`）真实计算 |
| P1-2 | 真实文件选择与上传进度 | 已关闭：系统文件选择器 + 真实 multipart 上传，进度条与结果落库 |
| P1-3 | 公告 | 已关闭（全栈，实测通过） |
| P1-4 | 签到 | 已关闭（全栈，实测通过） |
| P1-5 | 连麦 | 代码与信令路径已具备，**双端真实连麦未验收** → NOT VERIFIED |
| P1-6 | 课件预览与下载 | 已关闭（PDF 应用内、Office 外部打开、下载校验） |
| P1-7 | 课程封面 | 已关闭 |
| P1-8 | 删除课程 / 编辑考试 | 部分关闭：章节/课时/资料删除与考试编辑可用，课程整体删除未做（需产品确认级联策略） |
| P1-9 | 陈旧直播记录 | **未关闭**：`live_room` 存在 12-21 的 `status=1` 陈旧记录，双轨并存待统一 |
| P2 | 接口响应外壳不一致（根级 `items`/`id` 与 `code+data` 混用） | 未关闭，如实记录 |
| P2 | `total_score` 语义为试卷满分而非得分 | 未关闭，报告中已注明 |
| P2 | 教师访问学生接口返回 200 空列表 | 未关闭，无数据泄露 |
| P2 | 签到接口参数命名 snake_case 与 camelCase 不一致 | 未关闭 |
| P2 | 引导页（onboarding）状态未持久化，每次冷启动重现 | 本轮新发现，未修复 |

---

## 10. 未通过 / 未验证 / 阻塞清单（红线核对）

| 红线条件 | 结论 |
|---|---|
| 老师要求的全部必要功能已实现 | 基本满足；直播双端与邮箱验证码链路未验证 |
| 正式业务路径无 Mock | 满足 |
| 无无效业务按钮 | 满足（主流程） |
| 教师能真实上传视频与课件 | 满足 |
| 学生能真实播放视频与打开课件 | 满足 |
| 师生业务数据正确同步 | 满足（接口与库核对一致） |
| 学习记录与成绩持久化 | 满足 |
| 在线考试完整链路 | 满足（88 分链路） |
| 直播与 AI 完成真实服务验证 | AI 满足；**直播仅到记录层，音视频未验证** |
| 权限隔离正确 | 基本满足（教师调学生接口宽松，P2） |
| 无影响正常使用的崩溃 | 满足（本轮无崩溃） |
| 最终签名 APK 可安装运行 | 满足（模拟器） |
| 教学内容丰富且符合真实课程场景 | 满足（8 门课程、真实视频/PDF/PPTX/DOCX） |
| 部署与交接文档完整 | 本报告同批交付 |

**结论：本阶段不宣布“全部通过”。** 已 PASS 的部分均有真实运行证据；直播双端音视频、真实邮箱验证码注册/找回密码、Android 11 真机、倍速/全屏交互、异常断网与后端停机提示等为 **NOT VERIFIED**；陈旧直播记录与接口外壳不一致为未关闭的已知缺陷。

---

## 11. 证据索引

- 自动化报告：`app\build\reports\tests\testDebugUnitTest\`、`app\build\reports\lint-results-debug.html`、`server-java\target\surefire-reports\`
- 部署前后媒体校验：`_content\media-before-redeploy.sha256`
- 接口验收脚本与结果：`_content\accept_p2.py`、`accept_p4.py`、`accept_p4b.py`、`accept_files.py` 及对应 `accept_result*.json`
- 截图：`docs\phase3-screens\`（32 张）、`_shots3\`（含 `40`–`55` Release APK 实测截图、`60`–`68` 学情页改造实测截图）
- 日志：`server-java\tomcat-base\logs\`、`server-live\logs\`
- 学情数据播种脚本与备份：`_content\seed_cohort.sql`、`_db_backup\before_cohort_20261223.sql`

---

## 12. 学情页口径修复与班级可视化（v1.2.0）

### 12.1 问题

教师端「学生学习情况」原先直接铺开 `GET /teacher/students` 的明细，而该接口按「学生 × 课程」返回：
同一名学生选了 14 门课就出现 14 条记录，页面显示“共 14 名学生”，且 14 条全叫「演示学生 @demo_student」。
页面只有单条进度条，没有班级级视图，答辩现场极易被质疑数据真实性。

### 12.2 修复内容

| 项 | 改造前 | 改造后 |
|---|---|---|
| 学生计数 | 按选课记录计（14 条 → “14 名学生”） | 按 `student.id` 聚合（14 条 → 1 名学员），人数为真实学生数 |
| 进度/成绩 | 单条课程进度 | 该生所有课程的平均完成率、平均分（仅统计有考试的课程） |
| 班级指标 | 无 | 在读学员数、平均完成率、考试平均分、近 7 日活跃人数 |
| 可视化 | 仅进度条 | 完成率分布（0-19/20-39/40-59/60-79/80-100）、成绩分布（<60/60-69/70-79/80-89/90-100）柱状图 |
| 卡片信息 | 姓名 + 课程 + 进度 | 排名、状态标签（优秀≥80% / 达标≥50% / 待跟进）、课程门数、考试次数、最近学习 |
| 详情 | 单门课程 | 该生全部课程逐门列出进度与分数 |

实现方式：只改客户端 `TeacherStudentsScreen.kt`，沿用现有接口，不新增协议、不引入图表库（柱状图用 Compose 布局自绘），未改动任何已有用户与业务数据。

### 12.3 演示数据（真实入库，可 SQL 对照）

新增 8 名学员：`zhangming`、`lisiyuan`、`wangqi`、`chenyu`、`zhaolin`、`sunhao`、`zhoujia`、`wuting`，
统一密码 `Student123456`（哈希复用演示账号，可直接登录），共 21 条选课、20 组学习进度、12 份已批阅答卷。
按学生聚合后的口径：

| 学员 | 课程数 | 平均完成率 | 平均分 | 最近学习 |
|---|---|---|---|---|
| 张明 | 3 | 90% | 90 | 2 小时内 |
| 周佳 | 4 | 88% | 91 | 1 小时内 |
| 陈宇 | 3 | 83% | 90 | 5 小时内 |
| 李思远 | 2 | 67% | 78 | 1 天前 |
| 赵琳 | 2 | 67% | 52 | 9 天前 |
| 孙浩 | 2 | 47% | 52 | 12 天前 |
| 王琪 | 2 | 45% | 68 | 3 天前 |
| 吴婷 | 2 | 24% | 58 | 2 天前 |
| 演示学生（历史数据） | 14 | 20% | 70 | 20 小时前 |

页面实测：**9 名学员、平均完成率 59%、考试平均分 72、近 7 日活跃 7 人**；
完成率分布 0/2/2/2/3，成绩分布 3/1/2/0/3，与上表逐一吻合。

### 12.4 验证

| 项 | 结果 | 状态 |
|---|---|---|
| 单元测试 | 新增 6 个用例（去重、平均分口径、状态阈值、活跃判定、分档统计），全量 **9 suites / 65 tests / 0 failures** | PASS |
| Lint | 0 errors / 18 warnings（与改造前一致，未新增问题） | PASS |
| 真机/模拟器 | Android 16 模拟器安装 v1.2.0 后实测：指标卡、两张分布图、排序、课程筛选、详情弹窗均正常 | PASS |
| 原始口径缺陷 | “14 名学生实为 1 人 14 条选课”已修复 | PASS |
| 真机 | 仍无实体 Android 11 设备 | NOT VERIFIED |

截图证据：`_shots3\64-students-new.png`（总览+图表）、`65-students-list.png`（学员列表）、
`66-student-detail.png`（详情弹窗）、`67-sort-by-score.png`（按成绩排序）、`68-filter-empty.png`（课程筛选）。

### 12.5 课程维度统计（v1.2.1 追加）

12.4 完成后仍有一个缺口：只能看到全班汇总，无法横向比较各门课，也不能一键切到某门课看该课统计。
本版补上课程维度：

| 改动 | 说明 |
|---|---|
| 课程完成情况卡片 | 逐门列出「选课人数 / 平均完成率 / 均分」，按人数降序；点击任一行即切换到该课程范围 |
| 统计范围提示 | 指标卡上方显示当前范围（全部课程 / 具体课程名）与学员数，避免把单课数据误读成全班数据 |
| 指标与图表联动 | 选中课程后，在读学员、平均完成率、考试平均分、活跃人数及两张分布图全部按该课程重算 |
| 学生卡片 | 单课程视图下不再显示「1 门课」，直接显示账号，避免误导 |
| 课程 chips 排序 | 与课程完成情况一致，人数多的排前面 |
| 无成绩空态 | 成绩分布无数据时不再画空坐标轴，改为一行「当前范围内暂无数据」 |

课程口径与数据库直查对照（`course_enrollments` / `exam_attempts status='submitted'`）：

| 课程 | 页面显示 | SQL 直查 | 结论 |
|---|---|---|---|
| Android 移动应用开发 | 5 人 / 46% / 均分 72 / 活跃 4 / 成绩分布共 4 人 | 选课 5、有成绩 4 | 一致 |
| Kotlin 协程与异步编程 | 5 人 / 71% / 考试平均分"暂无" / 成绩分布 0 人 | 选课 5、有成绩 0 | 一致 |
| Java 面向对象程序设计 | 4 人 / 54% / 均分 76 | 选课 4、有成绩 4 | 一致 |
| 数据库原理与 MySQL | 4 人 / 67% / 均分 88 | 选课 4、有成绩 4 | 一致 |

| 项 | 结果 | 状态 |
|---|---|---|
| 单课程统计 | Android 课程：5 名学员、46%、均分 72、4 人活跃；完成率分布 1/1/2/0/1，成绩分布 1/1/1/0/1（截图 77） | PASS |
| 无考试课程 | Kotlin 协程 71%、考试平均分"暂无"、成绩分布显示紧凑空态（截图 76） | PASS |
| 课程维度横向对比 | 15 门课人数/完成率/均分同屏可比（截图 72/75） | PASS |
| 单元测试 | 新增 3 个用例（课程汇总、排序、单课程口径），全量 **9 suites / 68 tests / 0 failures** | PASS |
| Lint | 0 errors / 18 warnings（未新增） | PASS |
| 设备实测 | v1.2.1 Release 覆盖安装，`adb pull` 回读设备 base.apk SHA-256 与本地构建一致 | PASS |

截图证据：`_shots3\72-students-course-overview.png`、`_shots3\75-students-v121.png`（课程完成情况）、
`_shots3\76-single-course-empty-chart.png`（单课程+空态）、`_shots3\77-single-course-with-score.png`（单课程含成绩分布）。


