# 知行课堂 SmartLearning 师生双端系统集成报告

- 集成分支：`integration/full-system-local`
- 集成分支基线：`f576459`（教师端），学生端基线 `4073807`
- 集成目录：`D:\AndroidProjects\SmartLearning_Integration`（git worktree，与原仓库 `D:\AndroidProjects\SmartLearning` 共用对象库）
- 集成日期：2026-12-21
- 提交方式：本地提交，未推送远端

---

## 1. 集成目标与范围

| 目标 | 说明 | 结果 |
| --- | --- | --- |
| 分支合并 | 把学生端 (`4073807`) 与教师端 (`f576459`) 合成一条可编译、可运行的主线 | 已完成（线性快进，无冲突） |
| 后端真实化 | 教师端所有页面从 Mock 数据切换为真实 API + MySQL | 已完成 |
| 双端闭环 | 教师建课/建题/建卷/发布 → 学生作答/提交 → 教师批阅/发布成绩 → 学生查成绩 | 已完成（API 与 UI 双向验证） |
| 全链路可运行 | Tomcat 9 + MySQL 8.4 + Android 模拟器 | 已完成 |
| 文档交付 | 7 份中文验收文档 | 已完成（docs/ 目录） |

**明确不在本次范围**：正式生产部署、HTTPS/域名、CDN、直播服务（`server-live`）的生产化配置、iOS 端。

---

## 2. 分支与仓库结构

```
D:\AndroidProjects\SmartLearning                  # 原仓库（学生端主线工作区）
D:\AndroidProjects\SmartLearning_UI_Acceptance    # 原 UI 验收 worktree（feature/auth-ui）
D:\AndroidProjects\SmartLearning_Integration      # 本次集成分支 worktree（integration/full-system-local）
├─ app/                    # Android 客户端（Kotlin + Compose）
├─ server-java/            # Java Servlet 后端（Maven，WAR）
│  ├─ database/migrations/ # 迁移脚本 V001–V004
│  ├─ scripts/             # init-db / deploy / start / run
│  └─ config/              # 本机配置（gitignore，不提交）
└─ server-live/            # 直播服务（Spring Boot，本次未启动，见第 6 节）
```

合并方式为**快进合并**：`4073807` 是 `f576459` 的祖先，两分支本身无分叉，因此不产生冲突，也没有丢失学生端提交。

被 `.gitignore` 忽略、需在集成目录重新放置的本地配置（已复制，未提交）：

- `local.properties`（Android SDK 路径）
- `server-java/config/application.properties`（数据库、SMTP、AI Key）
- `server-java/config/local.env`（JDK/Tomcat/MySQL 路径、数据库口令）

---

## 3. 环境清单（实测）

| 组件 | 版本/路径 | 状态 |
| --- | --- | --- |
| JDK | `D:\Software\JDK`（21.0.10） | 正常 |
| Maven | `server-java\mvnw.cmd`（Wrapper） | 正常（离线模式 `-o` 可用） |
| Tomcat | 9.0.115，CATALINA_BASE = `server-java\tomcat-base`，HTTP 8080 / shutdown 8055 | 正常 |
| MySQL | 8.4.8，库 `smartlearning`，应用账号 `smartlearning_app` | 正常 |
| Android SDK | `D:\Software\AndrioSDK`（platform-tools / emulator） | 正常 |
| 模拟器 | `emulator-5554`，Pixel_5，API 30（Android 11） | 正常 |
| 包名 | `com.zhixing.smartlearning` | — |

**环境坑（已记录到启动手册）**：系统 `PATH` 缺少 `C:\Windows\System32`，运行 `mvnw.cmd`、`powershell` 前需补：

```powershell
$env:PATH="C:\Windows\System32;C:\Windows;C:\Windows\System32\WindowsPowerShell\v1.0;"+$env:PATH
$env:JAVA_HOME="D:\Software\JDK"
```

---

## 4. 集成过程中的关键改造

### 4.1 数据库：补齐迁移与字段

| 问题 | 处理 |
| --- | --- |
| 仓库只应用到 V001/V002，学生商城/社区相关表缺失 | 用 `scripts/init-db.ps1` 应用 V003 |
| 教师题库接口 500：`questions` 缺 `enabled` 列 | 新增幂等迁移 `V004__teacher_question_enabled.sql`（`information_schema` 判存在再 `ALTER`），已应用 |
| 迁移前无回滚点 | `mysqldump` 全库备份 `D:\AndroidProjects\_db_backup\smartlearning_before_integration.sql`（93 KB） |

当前 `schema_migrations` 记录 V001–V004。

### 4.2 后端：教师端 API 从无到有

新增 `dao/TeacherInsightDao.java`，所有查询以 `teacher_id` 为数据边界（教师的课程 → 章节/课时/题目/考试/学生/讨论），避免越权读取他人数据。

新增/扩展的教师接口（共 20 条，均已在运行实例上验证）：

| 分类 | 接口 |
| --- | --- |
| 工作台 | `GET /api/v1/teacher/dashboard` |
| 题库 | `GET/POST /api/v1/teacher/questions`、`PUT/DELETE /api/v1/teacher/questions/{id}`、`POST /api/v1/teacher/questions/{id}/enabled` |
| 考试 | `GET /api/v1/teacher/exams`、`GET /api/v1/teacher/exams/{id}`、`POST .../{id}/publish`、`POST .../{id}/unpublish`、`POST .../{id}/release` |
| 阅卷 | `GET /api/v1/teacher/attempts/{id}`、`POST /api/v1/teacher/attempts/{id}/grade` |
| 学情 | `GET /api/v1/teacher/students?course_id=` |
| 讨论 | `GET /api/v1/teacher/discussions?course_id=` |
| 直播 | `GET /api/v1/teacher/live-sessions` |
| 资源 | `DELETE /api/v1/teacher/resources/{id}` |

契约修正（集成中发现的真实缺陷）：

1. `CreateQuestionRequest` 缺 `answerKey`：填空/简答题无法保存参考答案。已补，参考答案存为 `question_options(key='REFERENCE')`。
2. `CreateExamRequest` 缺 `startAt/endAt`：教师无法设置考试时间窗。已补，统一按 ISO-8601 转 UTC 入库。
3. 同一题目重复加入考试会 500。已改为业务校验：返回 400「同一道题目不能重复加入考试」。
4. `GradeItemRequest` 原按 `answerId` 定位，教师端只有 `questionId`。已改为 `(answerId, questionId, score)`，服务端按 `questionId` 反查。
5. `Tx.translate` 只打印异常类名，无法排错。已改为输出类名 + SQLState + message。
6. 学情页“课程进度”原按“已完成课时数/总课时数”计算，导致有观看记录但未看完的课程显示 0%，与学生端“继续学习”口径不一致。已改为按课时观看比例折算（完成记 100%，否则按 `watched/duration` 计，未学习计 0，再取平均）。

### 4.3 Android：教师端真实化

新增 `data/repository/TeacherRepository.kt`（真实 `TeacherApi`），并把 7 个教师页面从 `MockTeacherRepository` 切换到它：

`TeacherWorkbenchScreen`、`TeacherQuestionBankScreen`、`TeacherExamManageScreen`、`TeacherStudentsScreen`、`TeacherDiscussionManageScreen`、`TeacherLiveManageScreen`、`TeacherCenterScreen`。

其他客户端改造：

| 改动 | 说明 |
| --- | --- |
| `TeacherApi` 增补端点与 DTO | dashboard / questions / exams / students / discussions / 资源删除 / 发布成绩 / 批阅 |
| 新增 `TeacherGradeDialog.kt` | 批阅弹窗：客观题只读展示系统判分，主观题录入分数，可勾选“保存后立即发布成绩”；整行可点击切换，避免只能点中小方框 |
| `TeacherExamManageScreen` | 接入“批阅”入口与“发布成绩”按钮；待批阅答卷显示“待批阅 · 客观题 N 分”，不再显示成 0 分 |
| `TeacherQuestionBankScreen` | 题型扩为 5 种（单选/多选/判断/填空/简答），填空/简答隐藏选项、参考答案可空 |
| `StudentHomeScreens.kt` | 待办详情页从占位文案改为**按任务类型分流**：考试 → 去考试；视频 → 去学习；直播 → 提示从课程直播入口进入 |
| `TeacherRepository` | 提交时间由 UTC ISO 原文格式化为本地 `yyyy-MM-dd HH:mm`；填空/简答不再把参考答案当作选项 A 展示 |
| `AppPreferences` | 教师端“消息提醒”开关由内存态改为 `SharedPreferences` 持久化（原 `MockSettingsRepository` 已删除） |

---

## 5. 双端业务闭环验证（真实数据）

一次完整链路（模拟器 + 真实后端 + 真实库）：

1. 教师登录 → 工作台显示 4 门课程 / 1 名学生 / 7 场考试 / 1 场直播。
2. 教师进入“考试管理” → 第三张卡片显示“1 人提交”。
3. 学生登录 → 首页待办出现“参加《自动验收考试》”→ 待办详情 → “去考试”→ 考前须知（20 分钟 / 2 题 / 100 分 / 剩余 1 次）。
4. 学生答题（单选 A + 简答文本）→ 提交 → 成绩报告提示“成绩尚未发布，教师批阅完成后可查看逐题解析”。
5. 教师“查看成绩”→ 显示“待批阅 · 客观题 50”。
6. 教师“批阅”→ 简答给 20 分 → 保存，列表变为 `70/100`。
7. 教师“发布成绩”→ 学生端成绩报告可见 70 分，逐题显示我的答案、正确答案、解析与得分。

对应接口返回（真实响应节选）：

```json
{"attempt_id":10,"score":70,"objective_score":50,"subjective_score":20,
 "graded":true,"result_released":true,
 "questions":[{"question_id":14,"my_answer":"A","correct_answer":"A. 80","my_score":50,"graded":true},
              {"question_id":15,"my_answer":"Client sends SYN to sync sequence numbers","my_score":20,"graded":true}]}
```

---

## 6. 已知限制与未完成项（如实记录）

| 项 | 现状 | 影响 |
| --- | --- | --- |
| 直播 | `server-live`（8081）未启动，Zego 未配置；教师“直播管理”可读到数据库中的直播场次，但开播/连麦未验证 | 直播相关能力标注为“未验证” |
| AI 助教 | 后端 AI 接口存在，本机 `AI_MODEL=deepseek-flash` 未确认是否为服务端合法模型名，未做端到端提问验证 | 标注为“未验证”，不影响主流程 |
| 教师端新建课程/章节/课时/资料上传 | 接口已存在，UI 仅做了页面可进入性检查，未逐流程点击 | 标注为“部分验证” |
| `lintDebug`、`testDebugUnitTest` | 未执行（本次以 `assembleDebug` + 手工 UI 验收为主） | 无静态检查报告，需补 |
| 验收测试数据 | 库中保留“自动验收考试/自动验收考试2/自动验收题”等测试数据 | 交付前可执行清理脚本（见 SYSTEM_ACCEPTANCE 附录） |

---

## 7. 结论

学生端与教师端已在同一分支上完成真实集成：后端从 Mock 补齐为以教师身份为边界的真实查询与写入，Android 端 7 个教师页面全部走真实接口，学生端待办详情补齐了到考试的跳转，并修复了提交时间显示、简答题选项错显、待批阅被显示为 0 分、进度口径不一致等缺陷。师生闭环已在模拟器上以真实数据跑通并留存截图与接口证据。

直播与 AI 能力属于外部依赖，未在本机验证，文档中按“未验证”标注，不作通过结论。
