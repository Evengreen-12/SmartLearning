# 学生端需求与完成情况

本文档对照任务书「学生端全栈开发」要求，逐项说明实际实现位置与验证状态。

状态定义：

- **PASS**：已在真实后端（Tomcat + MySQL）或自动化测试中实际验证；
- **FAIL**：测试失败；
- **NOT VERIFIED**：代码已实现，但未在本机环境实际走通 UI；
- **BLOCKED**：依赖外部服务/配置，当前环境无法验证。

## 1. 功能清单

| 功能 | 实现位置 | 状态 |
| --- | --- | --- |
| 课程分类与课程广场（搜索、分类、最新/最热、分页） | `ui/student/courses/CoursesScreen.kt` + `data/repository/CourseRepository.kt` + `CourseService` | PASS（API + 模拟器） |
| 课程详情、章节、订阅 | `ui/student/course/CourseDetailScreen.kt` + `CourseContentRepository` | PASS（API） |
| 我的课程与进度 | `MyCoursesScreen.kt` + `MyCoursesRepository` | PASS（API + 模拟器） |
| 视频课时、断点续播、资料 | `VideoLessonScreen.kt` + `LessonRepository` | PASS（接口/进度）；播放画面 BLOCKED |
| 学习进度区间上报与完成判定 | `POST /lessons/{id}/progress` + `LearningDao` | PASS（单测 + 实机 API） |
| 首页聚合（统计/继续学习/待办/公告/推荐） | `StudentHomeScreen.kt` + `HomeRepository` | PASS（API + 模拟器） |
| 待办详情 / 全部待办 / 公告 | `StudentHomeScreens.kt` + `HomeRepository` | PASS（API） |
| 在线考试（五题型、自动保存、交卷） | `StudyScreens.kt#ExamTakingScreen` + `ExamService` | PASS（API + 单测） |
| 成绩中心 / 错题中心 | `StudyScreens.kt` + `/scores`、`/wrong-questions` | PASS（API） |
| 讨论区（分类、发帖、回复、删除权限） | `DiscussionScreen.kt` / `DiscussionDetailScreen.kt` + `SocialService` | PASS（API + 单测） |
| 直播列表 | `StudyScreens.kt#LiveClassScreen` + `/live-sessions` | PASS（列表）；播放 BLOCKED |
| AI 课程助教 | `AiAssistantScreen.kt` + `AiService` | 接口 50301 正确返回；真实调用 BLOCKED（未配置 Key） |
| 学情总览 / 足迹 / 单课学情 | `ui/student/analytics/*` + `AnalyticsRepository` | PASS（API） |
| 个人资料 / 头像 / 编辑 | `ProfileScreen.kt` / `ProfileEditScreen.kt` + `ProfileRepository` | PASS（API） |
| 学习资产（收藏/笔记/帖子/记录） | `LearningAssetsScreen.kt` + `AssetsRepository` | PASS（API） |
| 设置（消息提醒） | `SettingsScreen.kt` + `SettingsRepository` | PASS（本地状态） |
| 智能推荐 | `/courses/recommendations` + `HomeRepository` | PASS（单测：排除已订阅） |

## 2. 关键业务规则

1. **订阅门槛**：未订阅访问课时/讨论/进度/考试返回 `40302`（`CourseService.requireEnrolled`）。
2. **进度完成**：服务端按观看区间并集计算覆盖率，达到 `LEARNING_COMPLETION_RATIO`（默认 0.9）才标记完成；拖动跳变不产生有效区间。
3. **考试安全**：取题接口不返回 `correct_answer` / `analysis` / 选项正误；判分全部在服务端。
4. **正式卷成绩**：`result_released=0` 时结果接口返回 `40014`；含主观题未批阅时 `total_score` 为 null。
5. **交卷幂等**：重复交卷返回 `40905`；超时由服务端按 `deadline_at` 结算。
6. **身份来源**：权限一律取 `AuthFilter` 校验后的 `CurrentAuth`，不信任客户端提交的 user_id/role。
7. **AI**：客户端不持有 API Key；未配置返回 `50301`，不返回伪造回答。
8. **视频区间**：客户端仅上报真实播放区间（`WatchSegmentTracker`），服务端再次合并校验。

## 3. 明确的限制与待人工验收

- 视频示例地址为 Google 公共样例视频，本机模拟器无外网，播放画面无法验证；接口与进度上报已验证。
- AI 需在 `config/application.properties` 配置 `AI_BASE_URL / AI_API_KEY / AI_MODEL` 后才能真实回答。
- 直播需自行启动 MediaMTX（或其他 RTMP/HLS 服务）并写入 `stream_url`，否则播放失败属真实失败。
- 「课程作业」后端暂无独立作业表/接口，课程页作业 Tab 展示为空；考试类任务真实返回。
