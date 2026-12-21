# 遗留代码清理与最终质量验收报告

- 分支：`integration/full-system-local`
- 时间：2026-12-21
- 范围：Android 客户端（`app`）、Java 后端（`server-java`）、直播服务（`server-live`）
- 约束：**不删除任何真实业务/验收数据**；不推送 GitHub；不合并 `main`/`dev`

---

## 1. 三个 Mock Repository 的引用分析（结论先行）

| 文件 | 内部包含的假数据 | 全工程引用数 | 结论 |
| --- | --- | --- | --- |
| `data/mock/MockTeacherRepository.kt` | 假教师/学生/考试/讨论/直播数据（约 33 KB） | **0** | 死代码 |
| `data/mock/MockLiveRepository.kt` | 公开 HLS 测试流 `test-streams.mux.dev/x36xhzz`、假弹幕 | **0** | 死代码 |
| `data/mock/MockLiveChatRepository.kt` | 内存级假聊天记录 | **0** | 死代码 |

引用分析方法：对 `app/src`（含 `main` 与 `test`）全量 `Select-String` 检索
`MockTeacherRepository|MockLiveRepository|MockLiveChatRepository|data.mock`，命中结果**只出现在这三个文件自身**，
唯一的"外部痕迹"是两处过时注释（`ProfileScreen.kt`、`CourseMoreScreen.kt`），并非真实调用。

因此：**没有任何页面、ViewModel、导航路由或仓库依赖 Mock 数据**，不存在"把假数据换成真接口"的替换工作量，
三个文件与 `data/mock` 目录按死代码安全删除，未删除任何仍被使用的业务代码。

## 2. 每一项"模拟功能"的真实数据落点

| 功能 | 真实数据来源（本轮复核） |
| --- | --- |
| 教师课程 / 章节 / 课时 / 资料 | `TeacherCourseRepository` → `TeacherApi` → Tomcat `/api/v1/teacher/**` |
| 教师工作台（课程数/学生数/考试数/直播数/近期课程/待处理讨论） | `TeacherRepository.getDashboard()` → `GET /api/v1/teacher/dashboard` |
| 直播列表、开播、下播、聊天 | `LiveRepository` / `TeacherLiveRepository` → `server-live` `http://…:8081/api/v1/live/**`（ZEGO AppID 1484262810） |
| 直播聊天消息 | `live_message` 表（本轮实测读到 2 条历史消息，显示"实时聊天已连接"） |
| 考试列表 / 作答 / 交卷 / 成绩 / 错题 | `StudyRepository` → `/api/v1/exams`、`/exam-attempts/**`、`/scores`、`/wrong-questions` |
| 课程广场 / 详情 / 订阅 / 订单 / 评价 | `CourseRepository` / `CommerceRepository` → `/api/v1/courses/**` 等 |
| 首页聚合（统计、继续学习、待办、公告） | `HomeRepository` → `GET /api/v1/home` |
| AI 助教 / 章节总结 / 视频知识点 / 错题分析 | `AiRepository`、`CourseRepository`、`StudyRepository` → `/api/v1/ai/**`（服务端调用 DeepSeek，客户端不持 Key） |

直播的"在线成员列表"与"连麦状态"目前**没有对应 UI**，因此既没有伪造成员列表，也没有伪造连麦状态
（`LiveWatchScreen` / `TeacherLiveStartScreen` 中检索"在线/成员/人数/连麦"均为 0 命中）。这两项属于"未实现"，不是"假实现"。

## 3. 本轮删除的文件与代码及理由

### 3.1 文件级删除

| 文件 | 理由 |
| --- | --- |
| `data/mock/MockTeacherRepository.kt` | 全局 0 引用；含张明/王强/李同学等假数据，若被误用会污染演示 |
| `data/mock/MockLiveRepository.kt` | 全局 0 引用；含外部公开测试流地址与假弹幕 |
| `data/mock/MockLiveChatRepository.kt` | 全局 0 引用；内存假聊天 |
| 目录 `data/mock/` | 三个文件删除后为空目录 |

### 3.2 代码级清理

| 位置 | 清理内容 | 理由 |
| --- | --- | --- |
| `navigation/StudentDestination.kt` / `TeacherDestination.kt` | 删除 `Graph` 常量（`student_graph` / `teacher_graph`） | 全工程 0 引用，根导航图直接注册各页面，属废弃路由 |
| `data/model/Study.kt` | 删除 `ExamQuestion.correctIndex` | 仅为旧本地模拟数据保留，真实接口从不返回正确答案，恒为 -1 |
| `data/remote/StudentApi.kt` | 删除 `recommendations`、`resumeAttempt`、`likeDiscussion`、`aiConversation`、`interests`、`updateInterests` | 客户端 0 调用；后端接口全部保留（见 3.3），不影响服务端能力 |
| `data/remote/StudentDtos.kt` | 删除随之失效的 `RecommendationListDto`、`LikeDto`（讨论点赞）、`UpdateInterestsRequest`、`AiConversationDto`、`AiMessageDto` | 仅被上述被删方法使用 |
| `data/remote/TeacherApi.kt` | 删除 `createResource` 与 `TeacherResourceRequest` | 已被 `uploadResource`（multipart）取代，0 调用 |
| `res/values/strings.xml` | 删除 70 条 `UnusedResources` 文案 | lint 确认无任何 R 引用；含"智能答疑页面待实现""直播播放功能将在后端接入后开放"等易误导的过期文案 |
| `ui/student/profile/SettingsScreen.kt` | 版本行改为静态展示，移除"当前已是最新版本"假提示 | 属"只提示成功但没有真实请求"，且后端无更新检查接口 |
| `ui/teacher/TeacherCoursesScreen.kt` | 分类下拉改为读取后端 `/course-categories`；难度下拉与列表展示统一中文 | 原来写死 5 个分类名，且库中 `difficulty` 存量为英文 `intermediate`，列表显示成英文 |
| `data/model/Teacher.kt` | 新增 `CourseLevel`（展示/提交映射） | 统一 `difficulty` 的读写口径 |
| `data/repository/TeacherCourseRepository.kt`、`TeacherRepository.kt` | 课程 `level` 经 `CourseLevel.labelOf()` 映射；创建/更新用 `saveValue()` 写中文标签 | 消除"列表显示 intermediate"与"下拉项对不上"的不一致 |
| `ui/student/course/VideoLessonScreen.kt` | 增加 `@androidx.annotation.OptIn(UnstableApi::class)` | 消除 lint 的 6 处 `UnsafeOptInUsageError` 硬错误 |
| `app/build.gradle.kts` | `lint { disable += "ExpiredTargetSdkVersion" }` | `targetSdk=30` 是课程设计要求（Android 11 / 模拟器 API 30），该检查只针对 Google Play 上架 |
| 三处过时注释 | `ProfileScreen.kt`、`CourseMoreScreen.kt`、`StudentHomeScreen.kt` 中"数据来自本地假数据/Mock 仓库"的描述 | 与实际（全部真实接口）不符，误导后续维护 |

### 3.3 后端接口处理原则

本轮**未删除任何后端接口**。`/profile/interests`、`/discussions/{id}/like`、`/courses/recommendations`、
`/exam-attempts/{id}`、`/teacher/resources`（JSON 版）等仍保留在 `BusinessApiServlet` 与 `docs/API.md`，
只是客户端暂无入口（如"兴趣设置" UI 尚未实现、讨论点赞按钮未接）。两端一致的做法是：**服务端保留能力，客户端不保留死声明**。

## 4. 修改的页面与导航

| 页面 | 变化 |
| --- | --- |
| 教师端「课程管理」 | 分类 Chip 由后端分类动态生成（实测显示 编程开发/数学/英语/设计）；难度 Chip 为 入门/中级/进阶，选中态与库值正确对应；分类加载失败时显示错误文案并阻止提交 |
| 教师端「工作台 / 章节页」 | 课程行的难度由 `intermediate` 变为「中级」 |
| 学生端「我的 → 设置」 | 版本行不再可点击，不再弹"已是最新版本" |
| 学生端「视频学习」 | 仅补注解，行为不变 |
| 导航 | 未新增/删除任何可跳转路由，仅移除两个从未注册的 `Graph` 常量 |

## 5. 正式运行路径是否仍有 Mock 数据

检索范围：`app/src/main`（正式代码）。关键词：`Mock`、`假数据`、`模拟数据`、`示例数据`、`fake`、`sampleData`、`Random(`、`写死`、`硬编码`。

- `Mock*` 类：**0**
- 假数据/随机统计：**0**
- 示例人名（张明/王强/李同学/王同学/赵同学/周悦）：**0**（随 Mock 文件一并消失）
- `listOf(...)` 命中项均为 UI 用途（选项卡、颜色、相机选项、筛选项），非业务假数据
- `TODO/FIXME` 标记：全工程（Android + 两个后端）**0**

结论：**正式运行路径中已无 Mock 数据**。若后续需要 UI 预览或单测夹具，应在 `src/test` 或 `@Preview` 内部自行构造，不进入 `main`。

## 6. 验收数据保留情况

本轮**未执行任何 DELETE/TRUNCATE**，仅做只读统计（详见 `docs/ACCEPTANCE_DATA_INVENTORY.md`）。

| 表 | 行数 |
| --- | --- |
| `courses` | 6（含 10/12 两门验收课程） |
| `course_chapters` / `course_lessons` | 7 / 11 |
| `exams` | 12（其中标题含「验收」10 场） |
| `exam_attempts` / `exam_answers` | 13 / 44（attempt 12–15 完整保留） |
| `live_room` / `live_message` | 2 / 3 |
| `discussions` | 1 |
| `learning_progress` | 5 |
| `course_enrollments` | 5 |

唯一的数据写入来自"教师课程编辑保存"回归（课程 12 的 `difficulty` 由 `intermediate` 规范为 `中级`，`updated_at` 更新），属正常业务写入，不是清理。

## 7. 构建与自动化测试结果

| 项目 | 命令 | 结果 |
| --- | --- | --- |
| Android 编译 | `.\gradlew.bat --no-daemon -q assembleDebug` | EXIT=0，产出 `app/build/outputs/apk/debug/app-debug.apk` |
| Android 单测 | `.\gradlew.bat --no-daemon -q testDebugUnitTest` | EXIT=0，8 个套件 / **59 个用例 / 0 失败 0 错误** |
| Android Lint | `.\gradlew.bat --no-daemon -q lintDebug` | EXIT=0，**0 error**；warning 由 86 降到 **15**（DiscouragedApi×4、TypographyDashes×3、DefaultLocale×2、IconLocation×1、LockedOrientationActivity×1、MissingApplicationIcon×1、UnusedResources×1） |
| Java 后端 | `server-java\mvnw.cmd -B -o -q clean package` | EXIT=0，**63 个用例 / 0 失败**（6 个测试类） |
| 直播服务 | `server-live\mvnw.cmd -B -q clean package` | EXIT=0，**1 个用例通过**（离线模式缺 `junit-platform-launcher`，已改为联网构建解析） |
| Tomcat 部署 | `server-java\scripts\deploy.ps1 -SkipTests` | WAR 已部署到 `tomcat-base\webapps\ROOT.war` |
| 一键启动 | `scripts\start-all.ps1` | MySQL 体检通过 → 8080 就绪 → 8081 就绪 |

健康检查（实测响应）：

- `GET http://127.0.0.1:8080/api/v1/health` → `{"code":0,"message":"服务运行正常",...}`
- `GET http://127.0.0.1:8080/api/v1/health/db` → `{"code":0,"message":"数据库连接正常",...}`
- `GET http://127.0.0.1:8081/api/v1/live/health` → `{"service":"SmartLearning Live API","status":"ok"}`

## 8. 模拟器真实操作结果（emulator-5554，Pixel 5 / API 30）

| 步骤 | 结果 |
| --- | --- |
| 安装 APK | `Success`（覆盖安装，无数据丢失） |
| 教师登录 → 工作台 | 统计 6/1/12/1，近期课程显示「编程开发 · **中级** · 已发布」（清理前为 `intermediate`） |
| 教师端课程管理 | 3 门课程正常；「编辑」弹窗分类为后端真实 4 项，难度选中「中级」 |
| 编辑保存 | 弹窗关闭、列表刷新；MySQL 复核课程 12 `difficulty=中级`、`updated_at` 变更 |
| 退出登录 → 学生登录 | 首页显示真实学习数据（3 分钟/2 项待办/5 门课程/继续学习 01:35） |
| 学生端课程广场 | 真实分类与 4 门课程（含"已购买/免费"状态） |
| 学生端学习页 | 本周 3 分钟、连续 1 天、完成率 100%、目标 3/300 分钟；工具入口"1 场待参加/平均 49 分/4 道错题/1 场直播中" |
| 在线考试列表 | 5 场「【验收】五题型全链路考试」+ 得分/次数（attempt 12–15 数据完好） |
| 直播课堂列表 | 2 个房间（1 直播中 / 1 已结束），房间号与开播时间来自后端 |
| 直播观看页 | 进入成功，聊天区显示 2 条历史消息、"实时聊天已连接" |
| 我的 → 设置 | 版本行点击**不再弹出**"已是最新版本" |
| Logcat | `FATAL EXCEPTION` = 0，`Resources.NotFound` = 0，无 ANR |

被 Mock Repository "替换"的页面：**不存在**（三个 Mock 无任何引用），因此该项验收结论为"无需替换、无功能受影响"。

## 9. 尚未解决 / 尚未验证的问题

1. **直播推拉流未在模拟器起播**：`ZegoExpressEngine.loginRoom` 无回调（模拟器 RTC UDP 被宿主机代理拦截，`webgl.zego.im` 超时），页面停在"正在连接直播间…"。聊天、房间、鉴权均正常，属环境限制，需真机验证推拉流。
2. **在线成员列表 / 连麦**：无对应 UI，也未接 ZEGO 房间用户列表；当前既无真实实现也无假数据。
3. **课程「作业」Tab**：后端无作业表/接口，页面按设计展示空状态（`docs/STUDENT_REQUIREMENTS.md` 已记录），不是假数据。
4. **AI 助教**：链路为真实 `/api/v1/ai/**`，实际回答质量取决于服务端 `AI_API_KEY` 配置与上游额度；本轮未重新消耗额度做问答回归。
5. **Lint 剩余 15 条 warning**：均为风格类（硬编码 API 判断、破折号排版、默认 Locale、图标位置/自适应图标、锁定方向、1 条未使用资源），不影响功能，未强行改造以免引入回归。
6. **Git**：改动仅在本地工作区（未 commit/push），等待人工验收后再决定提交粒度。

## 10. 系统当前状态

- 主后端 `http://127.0.0.1:8080`、直播服务 `http://127.0.0.1:8081` 均在运行，健康检查通过。
- 模拟器已安装最新 APK，当前登录为 `demo_student`，可直接开始人工验收。
- 停止：`scripts\stop-all.ps1`；启动：`scripts\start-all.ps1`。
