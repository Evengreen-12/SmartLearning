# 知行课堂 SmartLearning —— 第一阶段全系统功能审计报告

- 审计对象：`D:\AndroidProjects\SmartLearning_Integration`（分支 `integration/full-system-local`，HEAD `fdc003e`）
- 被测产物：`release\SmartLearning_V1.0.apk`（versionName 1.0.0 / versionCode 2 / 包名 `com.zhixing.smartlearning`）
- 技术栈：Kotlin + Jetpack Compose / Java Servlet + Tomcat 9 / MySQL 8.4 / server-live（8081）
- 审计方式：静态全链路追踪（Compose → ViewModel → Repository → Retrofit → Servlet → Service → DAO → MySQL/文件系统）＋ 真实运行实测（模拟器 + 后端 + 数据库交叉验证）
- 审计日期：2026-12-22
- 阶段定位：**只审计、不重构**；未推送 GitHub，未合并 main/dev，未清空验收数据

---

## 0. 运行环境快照（本次审计实测时）

| 项 | 值 |
|---|---|
| MySQL | `smartlearning`，账号 `smartlearning_app`，44 张业务表 |
| 后端 | Tomcat 8080（`BusinessApiServlet` 单入口，115 条路由） |
| 直播服务 | server-live 8081（`live_room` / `live_message`） |
| 客户端 | AVD `SL_Release_API30`，1080×2340 / density 440，安装 Release 包 |
| 后端基址 | 模拟器 `10.0.2.2:8080`；真机 `http://<局域网IP>:8080` |
| 账号 | `demo_student/Student123456`（id 2）、`demo_teacher/Teacher123456`（id 3） |

> 说明：本轮所有"PASS"均要求同时满足 **界面真实操作 + 网络请求 + 数据库/文件落盘** 三方可验证，不以"页面存在""编译通过""接口能调"作为通过依据。

---

## 1. 页面清单（41 个 Screen）

### 1.1 公共认证（6）
`Splash`、`IdentitySelect`、`Login`、`StudentRegister`、`TeacherRegister`、`ForgotPassword`

### 1.2 学生端（21）
| 一级 | 二级/三级页面 |
|---|---|
| 首页 | `StudentHome`（今日学习/待完成/在学课程、继续学习、学习待办、最新公告、AI 助教悬浮入口） |
| 课程 | `Courses`（课程广场：搜索、分类、排序）、`CourseHome`、`CourseDetail`（简介/目标/难度/章节/评论/订阅）、`CourseMore`、`MyCourses` |
| 学习 | `Study`（本周概览/目标/课程学习/学习工具）、`VideoLesson`（播放器/AI 知识点/配套资料/上一课下一课）、`ExamIntro`、`ExamResult`、`LiveWatch` |
| 互动 | `Discussion`、`DiscussionDetail` |
| 我的 | `Profile`、`ProfileEdit`、`Settings`、`AnalyticsOverview`（学情）、`CourseAnalytics`、`LearningFootprint`、`LearningAssets`、`AssetPostDetail`、`NoteDetail`、`NotePublish`、`OrderList`、`AiAssistant` |

### 1.3 教师端（10）
`TeacherWorkbench`（工作台）、`TeacherCourses`（课程管理）、章节/课时管理（`TeacherChapterScreens`：章节管理、课时视频、资料管理）、`TeacherQuestionBank`（题库）、`TeacherExamManage`（考试/成绩/批阅）、`TeacherStudents`（学情）、`TeacherDiscussionManage`（讨论）、`TeacherLiveManage`（直播管理）、`TeacherLiveStart`（开播）、`TeacherCenter`（我的）

### 1.4 公共组件与弹窗
`ServerSettingsDialog`（服务器地址）、`ZhxErrorBanner`（表单错误条）、退出登录确认框、创建/编辑课程对话框、创建/编辑章节对话框、创建课时对话框、成绩详情弹窗、批阅答卷弹窗、Toast/Snackbar 反馈、直播聊天输入栏、AI 助教对话页

---

## 2. 后端接口清单（115 条，`BusinessApiServlet`）

| 域 | 主要接口（节选） |
|---|---|
| 认证 | `POST /auth/login/password`、`/auth/login/email-code`、`/auth/email-codes`、`/auth/register`、`/auth/password/reset`、`/auth/refresh`、`/auth/logout`、`GET /auth/me` |
| 课程（学生） | `GET /courses`、`/courses/recommendations`、`/courses/{id}`、`/courses/{id}/chapters`、`/courses/{id}/resources`、`POST /courses/{id}/enroll`、`/subscribe`、`/order`、`GET /my/courses` |
| 学习 | `GET /lessons/{id}`、`GET|POST /lessons/{id}/progress`、`POST /courses/{courseId}/resources/{resourceId}/complete`、`GET /home`、`/todos/{todoId}`、`/announcements` |
| 考试 | `GET /exams`、`POST /exams/{id}/start`、`PUT /exam-attempts/{id}/answers`、`POST /exam-attempts/{id}/submit`、`GET /exam-attempts/{id}/result`、`POST /exam-attempts/{id}/risk-events`、`GET /scores`、`GET /wrong-questions` |
| 互动 | `GET|POST /discussions`、`GET|DELETE /discussions/{id}`、`GET|POST /discussions/{id}/replies`、`POST /discussions/{id}/like`、`DELETE /discussion-replies/{id}` |
| 直播 | `GET /live-sessions`、`/live-sessions/{id}` |
| AI | `POST /ai/chat`、`GET /ai/conversations/{id}`、`/ai/chapters/{id}/summary`、`/ai/videos/{id}/knowledge`、`/ai/wrong-questions/{id}/analysis` |
| 个人/资产 | `GET|PUT /profile`、`/profile/interests`、`/assets/favorites`、`/assets/notes`、`/assets/posts`、`/assets/learning-records`、`/analytics/overview`、`/analytics/footprint`、`/analytics/courses/{id}`、`/orders`、`POST /orders/pay`、`/notes*`、`/feed/recommend` |
| 教师 | `GET|POST /teacher/courses`、`PUT /teacher/courses/{id}`、`publish|unpublish`、`chapters`（增/改/删/排序）、`lessons`（增/改/删/排序）、`POST /teacher/resources`、`/teacher/resources/upload`、`DELETE /teacher/resources/{id}`、`/teacher/questions`（增/改/删/启停）、`/teacher/lessons/{id}/videos/upload`、`/videos/import`、`DELETE /teacher/videos/{id}`、`/teacher/exams`（建/发布/撤回/发分）、`GET /teacher/attempts/{id}`、`POST /teacher/attempts/{id}/grade`、`POST /teacher/announcements`、`/teacher/live-sessions`（建/开播/结束）、`GET /teacher/dashboard`、`/teacher/students`、`/teacher/discussions` |
| 媒体 | `GET /videos/{id}/stream`（Range/206）、`GET /resources/{id}/download` |

---

## 3. 数据表清单（44 张）

`users`、`auth_sessions`、`student_profiles`、`email_verification_codes`、`courses`、`course_categories`、`course_chapters`、`course_lessons`、`course_enrollments`、`course_subscribe`、`course_order`、`course_review`、`course_resources`、`resource_completion`、`videos`、`video_subtitle_segments`、`questions`、`question_options`、`exams`、`exam_questions`、`exam_attempts`、`exam_answers`、`exam_risk_record`、`learning_progress`、`learning_sessions`、`learning_watch_segments`、`announcements`、`discussions`、`discussion_replies`、`discussion_likes`、`notes`、`note_comment`、`note_like`、`study_note`、`favorites`、`user_interests`、`user_behavior_log`、`course_recommendations`、`ai_conversations`、`ai_messages`、`ai_knowledge_cache`、`live_room`、`live_message`、`live_sessions`、`schema_migrations`、`alembic_version`

**关键关系**：`courses(teacher_id)` ← `course_chapters(course_id)` ← `course_lessons(chapter_id)` → `videos(lesson_id)`；`exams(course_id)` ← `exam_questions` ← `questions`；`exam_attempts(student_id, exam_id)` ← `exam_answers`；`learning_progress(student_id, lesson_id, course_id, position_seconds, completed)`；`live_room` / `live_message` 由 server-live 独占读写，`live_sessions` 为后端表（当前 0 行）。

---

## 4. 逐功能审计结果

状态定义：**PASS** 真实可用 / **FAIL** 实测失败 / **PARTIAL** 部分实现 / **NOT IMPLEMENTED** 未实现 / **NOT VERIFIED** 未实测 / **BLOCKED** 环境受限无法验证

### 4.1 公共认证

| 功能 | 结论 | 证据 |
|---|---|---|
| 账号密码登录（学生） | PASS | `204-result.png`，登录后进入学生首页，数据来自 `/home` |
| 账号密码登录（教师） | PASS | `229-teacher-home.png`，工作台数字与 DB 一致 |
| 启动页 / 身份选择 | PASS | `200-reopen.png` |
| 注册（学生/教师） | NOT VERIFIED | 页面与接口存在（`POST /auth/register`），本轮未跑通全流程 |
| 邮箱验证码登录 | NOT VERIFIED | 依赖 SMTP；未配置时不具备可用性（风险项） |
| 忘记密码 | NOT VERIFIED | 页面存在，依赖邮件通道 |
| 退出登录 | PASS | `187`→`188`，二次确认后回到登录页，令牌清空 |
| 服务器地址设置（登录页） | PARTIAL | 入口存在，本轮点击未弹出对话框（`192/193`），需复核点击热区 |

### 4.2 学生端

| 功能 | 结论 | 证据 / 说明 |
|---|---|---|
| 首页聚合（今日学习/待办/公告/继续学习） | PASS | `204`，与 `learning_progress`、`announcements` 一致 |
| 课程广场列表、分类筛选、排序 | PASS | `205`，卡片含免费/已购买状态 |
| 课程搜索 | NOT VERIFIED | 输入框存在，未实测关键词检索 |
| 课程详情（简介/难度/章节/评论/订阅态） | PASS | `206`，订阅前按钮为"订阅课程" |
| 订阅课程（写入 `course_enrollments`） | PASS | `207` 按钮变"继续学习"；DB 行数 5→6 |
| 章节目录展开/收起 | PARTIAL | 点击章节标题无展开反馈，仅箭头可点（`208`） |
| 课时视频播放（真实流） | PASS | `210`，`/videos/7/stream` 带 Bearer 播放，画面为真实上传内容 |
| 断点续播 | PASS | `218`，进入即定位 01:35，与 DB `learning_progress.position_seconds` 一致 |
| 进度回写 | PASS | 观看后 DB `learning_progress(lesson 19)` 写入 position=20 |
| 课时完成判定 | **FAIL** | 观看 20s / 视频 130s 即 `completed=1`，课程进度直接 100%（`226`），详见 P1-1 |
| 配套资料列表 | PASS | `209` 显示"审计资料.txt"，来自 `course_resources id=5` |
| 资料下载/打开 | PARTIAL | `212` 触发系统 HTML Viewer 空白页，无内置预览、无下载完成提示 |
| AI 知识点（真实 LLM） | PASS | `218` 生成 JDK/Gradle/模拟器要点，非模板文本 |
| AI 助教问答 | PASS | `221`→`223`，对"Gradle 和 JDK 的关系"给出结构化回答 |
| AI 输出排版 | PARTIAL | `**` 原样显示，Markdown 未渲染（P2） |
| 在线考试列表 | PASS | `215`，5 题/30 分钟/已用 1/2 次，与 `exams`、`exam_attempts` 一致 |
| 考试作答全流程（开始→作答→交卷→判分） | NOT VERIFIED | 本轮未重跑完整作答 |
| 成绩中心 | PASS | 首页/学习页显示平均 49 分，与 `exam_attempts` 计算一致 |
| 错题中心 | NOT VERIFIED | 入口显示 4 道错题，未进入明细 |
| 直播课堂（拉流） | PASS | 前序已实测：真机推流→模拟器拉流见画面（`156-live-now.png`） |
| 讨论区发帖/回复 | NOT VERIFIED | 接口齐全，本轮未操作 |
| 笔记 / 收藏 / 购买记录 / 学习足迹 | NOT VERIFIED | 入口存在（`225`），未逐页验证 |
| 学情（统计图表） | PASS（含缺陷） | `226`，柱状图与课程进度取自真实数据；"出勤率 0%"无数据来源（P2） |
| 个人资料编辑 / 头像上传 | NOT VERIFIED | 页面与 `GetContent` 选图逻辑存在 |
| 设置页（通知、隐私、协议、缓存、版本） | PASS | `227` |
| 修改密码 / 账号安全 | NOT IMPLEMENTED | 设置页无入口，仅"忘记密码"可用 |

### 4.3 教师端

| 功能 | 结论 | 证据 / 说明 |
|---|---|---|
| 工作台统计（课程/学生/考试/直播） | PASS | `229`：7 / 1 / 12 / 1，与 DB `courses=7`、`exams=12` 一致 |
| 快捷入口（建课/建考/开播） | PASS | 三卡均可跳转 |
| 课程列表、状态筛选、搜索框 | PASS | `185`，含草稿/已发布/已下架筛选 |
| 创建课程（草稿/发布） | PASS | `163`→`166`，DB `courses id=13` status=published |
| 编辑课程 | NOT VERIFIED | 对话框存在，未保存验证 |
| 课程封面 | PARTIAL | 仅文本框填 URL，无图片选择/上传；空封面在课程广场显示"暂无课程封面" |
| 下架课程 | NOT VERIFIED | 入口存在（红色"下架"） |
| 删除课程 | NOT IMPLEMENTED | 后端无 `DELETE /teacher/courses/{id}`，界面无入口 |
| 创建/编辑/删除章节 | PARTIAL | 新增 PASS（DB chapter 13）；点击章节标题误触"编辑章节"（热区设计问题）；删除未验证 |
| 章节/课时排序 | NOT VERIFIED | 后端有 `move` 接口，界面箭头未实测 |
| 创建课时 | PASS | DB `course_lessons id=19`，时长 1200s |
| 课时视频上传（选文件→上传→绑定） | PARTIAL | 后端实测 PASS（见下），**界面文件选择器在本机模拟器无法点选**（BLOCKED） |
| 视频二进制落盘 | PASS | `tomcat-base\videos\13\36d5c1ce….mp4`，5,373,381 B，与 `videos.file_size` 一致 |
| 视频流式播放（Range） | PASS | `Range: bytes=0-1023` → 206 + `Content-Range: bytes 0-1023/5373381`；HEAD 200 + `Accept-Ranges: bytes`；无 token 401 |
| 视频时长准确性 | **FAIL** | 时长取上传表单声明值（20s），未做媒体探测，导致完成判定错误 |
| 删除/替换视频 | NOT VERIFIED | 接口 `DELETE /teacher/videos/{id}` 存在 |
| 资料上传（真实存储） | PASS（API） | `course_resources id=5`，`file_url=/api/v1/resources/5/download`，教师端列表显示"审计资料.txt TXT 22 B 已上传"（`174`） |
| 资料上传进度 | **FAIL（表面实现）** | `TeacherChapterScreens.kt:642-643` 用 `delay(80)` 与 0.95 上限伪造进度 |
| 资料下载权限 | PASS | 未选课学生请求 → 403；已选课 → 200 |
| 题库管理（列表/筛选/启停/编辑/删除/新增） | PARTIAL | `231`：共 39 题与 DB 一致，题型/课程筛选可用；新增/编辑/删除未实测 |
| 考试管理（创建/发布/撤回/发分） | PARTIAL | `233`：12 场与 DB 一致，状态与操作按钮齐全；创建/撤回未实测 |
| 成绩查看 | PASS | `234`：演示学生 38/40，时间与用时与 `exam_attempts` 一致 |
| 人工批阅 | PARTIAL | `235`：逐题展示我的答案/系统判分；文案"我的答案"应为"学生答案"；主观题打分输入未验证 |
| 学生学习情况 | NOT VERIFIED | 入口存在 |
| 讨论管理 | NOT VERIFIED | 入口存在 |
| 公告发布 | **NOT IMPLEMENTED（客户端）** | 后端有 `POST /teacher/announcements`，App 内无任何调用入口 |
| 直播管理 / 开播 / 结束 | PARTIAL | 前序已实测开播推流、结束房间；本轮未复测 |
| 连麦 / 举手 | **NOT IMPLEMENTED** | 全仓 `连麦|举手|cohost` 命中 0 |
| 教师个人中心 | PARTIAL | `186`：姓名/账号/邮箱、消息提醒、清缓存、版本、退出；无改密/账号安全 |

### 4.4 权限与安全

| 项 | 结论 | 证据 |
|---|---|---|
| JWT + 会话活性校验 | PASS | `AuthFilter` 校验签名、会话、账号启用状态 |
| 学生越权访问教师接口 | PASS（已阻断） | 学生 token 请求 `teacher/dashboard|courses|students|questions|discussions|live-sessions` 全部 403 `{"code":40301}` |
| 教师越权操作他人课程 | PASS（代码层） | `CourseDao.requireCourseOwner` 覆盖课程/章节/课时/考试/题目 |
| 视频流鉴权 | PASS | 无 token 401，播放器注入 `Authorization` 头 |
| 资料下载鉴权 | PASS | 未选课 403 |
| 客户端敏感信息 | PASS | 签名口令在 `keystore.properties`（gitignore），未入仓、未打日志 |
| 明文 HTTP | 已知风险 | `network_security_config` 允许明文，仅限课程设计局域网演示 |

---

## 5. 真实运行验证记录（本轮实测）

| # | 操作 | 结果 | 落库/落盘证据 |
|---|---|---|---|
| 1 | 教师端创建课程 `AuditCourse1222` | PASS | `courses id=13`，status=published，teacher_id=3 |
| 2 | 创建章节 `AuditChapter` | PASS | `course_chapters id=13`，sort=1 |
| 3 | 创建课时 `AuditLesson` | PASS | `course_lessons id=19`，duration_seconds=1200 |
| 4 | 上传 5,373,381 B 视频 | PASS | `videos id=7`，`storage_path=…\videos\13\36d5c1ce….mp4`；`lesson.video_url=/api/v1/videos/7/stream` |
| 5 | Range 分段拉流 | PASS | 206 / `video/mp4` / `bytes 0-1023/5373381` |
| 6 | 上传资料 `审计资料.txt` | PASS | `course_resources id=5`，学生端"配套资料"可见 |
| 7 | 学生订阅该课程 | PASS | `course_enrollments` 5→6 |
| 8 | 学生播放该课时视频 | PASS | 画面真实渲染，时长 02:10，可暂停/倍速/全屏 |
| 9 | 断点续播 | PASS | 进入即 01:35，与 DB position 一致 |
| 10 | 题库/考试/成绩/批阅 | PASS（部分未跑） | 39 题 / 12 场 / 38 分 / 逐题判分 |
| 11 | AI 知识点 + AI 助教 | PASS | 真实 LLM 回复，含易错点与追问 |
| 12 | 学情图表 | PASS（含缺陷） | 时长/活跃天数/柱状图/课程进度均来自真实数据 |

**未完成实测（如实标注）**：注册、忘记密码、考试完整作答、讨论发帖与回复、笔记/收藏/收藏夹、学习足迹、AI 错题解析、教师端学生学习情况与讨论管理、头像与资料编辑、章节排序、课程编辑与下架。

**环境受限（BLOCKED）**：模拟器 DocumentsUI 的文件网格/列表项对注入点击无响应（类型筛选 chip、抽屉、视图切换均可点，唯独文件条目不可点），导致"界面选文件上传"无法自动化；同一文件走 multipart API 一次成功，故判断为**模拟器文件选择器环境问题，非产品缺陷**，但真机需人工点选复核。

---

## 6. 问题清单与分级

### P0（核心业务不可用 / 数据错误 / 越权 / 泄露）
本轮未发现 P0。越权、鉴权、落盘、拉流均实测通过。

### P1（必要功能缺失 / 表面实现 / 师生无法联动）
| 编号 | 问题 | 位置 | 影响 |
|---|---|---|---|
| P1-1 | 课时"完成"判定失真：时长取上传时声明值而非媒体真实时长，观看 20s 即 `completed=1`，课程进度直接 100% | `CourseService.java:332-336`、上传表单 `duration_seconds` | 学情、课程进度、任务完成率全部失真 |
| P1-2 | 资料上传进度条为模拟（`delay(80)` 递增至 0.95） | `TeacherChapterScreens.kt:585,642-643` | 大文件上传时用户无法判断真实进度 |
| P1-3 | 教师端无公告发布入口（后端接口存在但无客户端调用） | 全仓无 `teacher/announcements` 调用 | 教师无法向学生发通知，只能依赖预置数据 |
| P1-4 | 签到功能整体缺失（无表、无接口、无页面），学情仍展示"出勤率" | 全仓仅 1 处注释提及 | 任务书若要求签到则无法验收；出勤率恒为 0% 属误导 |
| P1-5 | 直播无连麦/举手 | 全仓 0 命中 | 互动直播能力不完整 |
| P1-6 | 资料打开体验断裂：txt 交给系统 HTML Viewer 显示空白，无内置预览/无"已下载"提示 | `VideoLesson` 配套资料点击 → 系统 Intent | 学生以为资料损坏 |
| P1-7 | 课程封面只能填 URL，不能选图上传；大量课程显示"暂无课程封面" | 创建/编辑课程对话框 | 课程广场观感与任务书"封面上传"不符 |
| P1-8 | 缺"删除课程"、缺"编辑/删除考试"（仅发布/撤回/发分） | 后端路由表 | 运营闭环缺失，误建数据无法清理 |
| P1-9 | 直播房间无兜底回收：`live_room.status=1` 长期残留，学生端显示"1 场直播中" | `live_room room_5e216c…` start_time=2026-12-21 | 陈旧状态误导学生 |

### P2（反馈不全 / 状态刷新 / 统计口径 / 体验）
| 编号 | 问题 | 位置 |
|---|---|---|
| P2-1 | 教师直播页文案错误：显示"麦克风（当前：后置摄像头）" | `TeacherLiveStartScreen.kt:517` |
| P2-2 | 课程难度直出英文 `intermediate`，其他课程为"中级" | 课程详情渲染 |
| P2-3 | AI 输出 Markdown `**` 未渲染，出现裸星号 | `VideoLesson` AI 知识点、`AiAssistant` |
| P2-4 | 批阅弹窗以"我的答案"指代学生答案，弹窗过高、内容溢出、滚动不畅 | `TeacherExamManage` 批阅弹窗 |
| P2-5 | 课程"学习目标"为空仍保留标题占位 | 课程详情 |
| P2-6 | 学情"出勤率 0%"无数据来源；"课程完成率 100%"与"今日 0 分钟"并存，口径冲突 | `AnalyticsOverview` |
| P2-7 | 设置页无"修改密码/账号安全"，仅能走忘记密码 | `Settings` |
| P2-8 | 章节标题点击误触"编辑章节"，展开需点箭头 | `TeacherChapterScreens` |
| P2-9 | 学生端直播聊天输入框未处理 `imePadding/navigationBarsPadding`（前序 uidump 显示被导航栏压住） | `LiveWatchScreen` 输入栏 |
| P2-10 | 文件选择器不带 MIME 约束（`GetContent()` 无参数），可选任意类型后再由业务层拒绝 | `TeacherChapterScreens.kt:102,659` |

### P3（视觉与文案）
长标题截断为 `Audit...`（课时卡）；"暂无课程封面"占位块与卡片风格不统一；资料卡图标单调；错误提示条与"还没有账号？"间距偏紧；学情柱状图 x 轴从"周三"起算，与自然周认知不符。

---

## 7. 表面实现 / Mock / 无效控件清单

| 类型 | 位置 | 说明 |
|---|---|---|
| 模拟进度 | `TeacherChapterScreens.kt:642-643` | 上传进度 `delay(80)` 递增到 0.95，与真实字节无关 |
| 无数据指标 | 学情"出勤率"、课程"任务完成率" | 无签到数据支撑，但作为指标展示 |
| 装饰性搜索 | 教师课程搜索、学生课程搜索 | 未实测过滤是否生效（保留观察） |
| 无入口能力 | `POST /teacher/announcements`、`DELETE /teacher/courses/{id}`、视频删除、考试编辑/删除 | 后端有或部分有，客户端无入口 |
| 空占位 | 课程"学习目标"、"暂无课程封面"、直播列表空态 | 占位标题未隐藏 |
| 陈旧状态 | `live_room status=1` 房间 | 服务端未做超时结束 |

> 未发现"硬编码统计数字"或"Mock Repository"：本轮抽查的教师工作台、题库数、考试数、成绩、学情图表、AI 回复均可回溯到数据库或真实模型调用。

---

## 8. 下一阶段修复计划（第二阶段建议顺序）

**第一批（P1，优先，工作量小、收益高）**
1. 视频时长改为服务端媒体探测（ffprobe 或 JavaCV/MediaInfo），`duration_seconds` 以探测值为准；完成后判定改为"覆盖时长 ≥ 90% 且 position ≥ 90%"，并写单元测试。
2. 资料/视频上传统一改为真实进度（OkHttp `RequestBody` 进度回调），删除 `delay` 造假逻辑。
3. 教师端补"发布公告"入口（复用 `POST /teacher/announcements`），列表支持撤回。
4. 课程封面改为"选图 + 上传"，服务端落盘并回写 `cover_img`；空封面时隐藏占位块改为设计占位图。
5. 资料点击改为内置预览（PDF/图片/文本）或"下载到本机后打开"，给出明确提示。

**第二批（P1/P2，需要服务端联动）**
6. 补齐签到（表 + 接口 + 教师发起/学生签到页），或明确移除"出勤率"指标。
7. 直播：房间超时自动结束（start_time + N 小时）、结束广播、学生端状态同步；连麦如需实现，需 server-live 增加双人推流/转发能力。
8. 补 `DELETE /teacher/courses/{id}`（级联校验）、考试编辑/删除。

**第三批（P2/P3，体验打磨）**
9. 修文案 bug（麦克风）、难度码值中文化、AI 输出 Markdown 渲染、批阅弹窗布局与文案。
10. 统一空态、占位、间距；学情口径统一（完成率、出勤率定义写清）。

**验收口径建议**：每项修复必须附"界面操作 + 抓包/日志 + 数据库/文件"三证，禁止以 Toast 或固定返回值作为完成依据。

---

## 9. 附录

### 9.1 本轮新增测试数据（未清理，保留可复现）
| 表 | 主键 | 说明 |
|---|---|---|
| `courses` | 13 | AuditCourse1222，published，teacher_id=3 |
| `course_chapters` | 13 | AuditChapter |
| `course_lessons` | 19 | AuditLesson，1200s |
| `videos` | 7 | 5,373,381 B，status=ok |
| `course_resources` | 5 | 审计资料.txt，TXT |
| `course_enrollments` | 新增 1 行 | student 2 → course 13 |

> 注：课程 13 目前对学生可见（已发布）。如需从学生端隐藏，教师在课程管理点"下架"即可，勿直接删库。

### 9.2 关键截图索引（`D:\AndroidProjects\_shots\`）
`172/173/174` 章节与资料管理 · `183/184` 文件选择器（列表态） · `204` 学生首页 · `205/206/207` 课程广场与订阅 · `209/210` 课时视频播放 · `212` 资料打开 · `215` 考试列表 · `218/221/223` AI 知识点与助教 · `226` 学情 · `229` 教师工作台 · `231` 题库 · `233/234/235` 考试管理与批阅

### 9.3 复现命令（节选）
```powershell
# 流接口分段验证
curl.exe -s -o NUL -w "%{http_code}" -H "Authorization: Bearer <token>" -H "Range: bytes=0-1023" http://127.0.0.1:8080/api/v1/videos/7/stream
# 账号登录
curl.exe -s -X POST http://127.0.0.1:8080/api/v1/auth/login/password -H "Content-Type: application/json" -d '{"identifier":"demo_student","password":"Student123456"}'
```

---

**审计结论**：系统主干（认证、选课、视频上传与流式播放、进度回写、题库/考试/成绩、AI 知识点与助教、直播推拉流）已具备真实可用能力，且鉴权边界清晰；主要短板集中在**教师端内容运营入口缺失**（公告、封面、删除）、**统计口径错误**（完成判定）、**表面实现**（上传进度）与**功能缺口**（签到、连麦、改密）。建议按第 8 节顺序进入第二阶段修复，本阶段不做重构。
