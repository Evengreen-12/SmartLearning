# 在线考试固定答辩题说明

本文档按老师答辩题逐项说明真实代码路径、类名、方法与关键位置。

## 1. Android 如何发起获取试题的网络请求

1. 入口页面：`app/src/main/java/com/zhixing/smartlearning/ui/student/study/StudyScreens.kt`
   中的 `ExamTakingScreen`。
2. 加载逻辑：`ExamTakingScreen.load()` 调用
   `StudyRepository.startExam(examId)`。
3. 仓库实现：`app/src/main/java/com/zhixing/smartlearning/data/repository/StudyRepository.kt`
   的 `startExam`：

```kotlin
suspend fun startExam(examId: String): ExamAttempt =
    apiCall { api.startExam(examId.toRemoteId()) }.toAttempt()
```

4. Retrofit 接口：`app/src/main/java/com/zhixing/smartlearning/data/remote/StudentApi.kt`

```kotlin
@POST("api/v1/exams/{id}/start")
suspend fun startExam(@Path("id") examId: Long): AttemptStartDto
```

5. 客户端初始化：`SmartLearningApp.onCreate()` 调用 `StudentServiceLocator.init(this)`，
   由 `ApiClientFactory.buildService(...)` 创建 Retrofit（OkHttp + `AuthHeaderInterceptor` 携带 Bearer Token）。
6. 后端路由：`server-java/.../servlet/BusinessApiServlet.java` 中
   `post("/api/v1/exams/{id}/start", ...)` → `ExamService.startAttempt(examId, studentId)`。

## 2. Retrofit 如何解析试题 JSON

1. `ApiClientFactory` 使用 `GsonConverterFactory`；后端 `Json.MAPPER` 全局 `SNAKE_CASE`。
2. DTO：`app/src/main/java/com/zhixing/smartlearning/data/remote/StudentDtos.kt`
   - `AttemptStartDto`：`attempt_id`、`deadline_at`、`questions`、`saved_answers`
   - `QuestionDto`：`id`、`question_type`、`stem`、`score`、`options[{key,content}]`
3. 逐字段 `@SerializedName("...")` 显式映射，避免命名策略不一致导致 null。
4. 映射为领域模型：`data/repository/Mappers.kt` 的 `QuestionDto.toQuestion(savedAnswer)`，
   生成 `ExamQuestion`（`/data/model/Study.kt`），题型枚举 `ExamQuestionType`
   （`single/multiple/judge/blank/short`）。
5. 服务端不下发 `correct_answer` 与 `analysis`，DTO 中也没有对应字段。

## 3. Compose 如何接收五种题型输入

文件：`ui/student/study/StudyScreens.kt`，组合函数 `QuestionAnswerArea`：

| 题型 | 控件 | 代码 |
| --- | --- | --- |
| 单选 / 判断 | `RadioButton` 列表 | `ExamQuestionType.SINGLE, JUDGE -> ...` |
| 多选 | `Checkbox` 列表，答案用逗号拼接 | `ExamQuestionType.MULTIPLE -> ...` + `toggleMultiple` |
| 填空 | `OutlinedTextField` 单行 | `ExamQuestionType.BLANK -> ...` |
| 简答 | `OutlinedTextField` 多行（`minLines=4`） | `ExamQuestionType.SHORT -> ...` |

`ExamTakingScreen` 使用 `var answers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }`
保存「题目 ID → 答案」，与界面状态同源。

> 说明：本项目考试页采用 Compose 状态 + Repository，不使用独立 ViewModel；
> 页面销毁前的答案已由服务端保存（见下一节），因此不会丢失。

## 4. 答案如何保存

1. 输入变化后 `LaunchedEffect(answers, attemptId)` 延迟 `SAVE_DEBOUNCE_MS = 800ms`，
   调用 `StudyRepository.saveAnswers(attemptId, answers)`。
2. `PUT /api/v1/exam-attempts/{id}/answers`，Body 由 `SaveAnswersRequest` 生成。
3. 后端 `ExamService.saveAnswers` 校验：题型、选项键合法性、超时；
   非法返回 `40013`，超时抛 `40012`。
4. 后端写入 `exam_answers`（`ExamDao.saveAnswer`，`UNIQUE(attempt_id, question_id)`）。

## 5. Android 如何提交答卷

1. `ExamTakingScreen.submit()`：
   - 校验未作答 → Snackbar 提示；
   - 先 `saveAnswers` 落库，再 `submitExam(attemptId)`；
   - 成功后调用 `getExamResult(attemptId)`；未发布（`40014`）时按「待发布」提示。
2. `StudyRepository.submitExam` → `POST /api/v1/exam-attempts/{id}/submit`。
3. 交卷结果 `ExamSubmitResult`：`objective_score`、`total_score`（主观题未批则为 null）、`graded`。

## 6. Java Servlet 如何接收答案

1. 路由：`BusinessApiServlet` 中
   - `put("/api/v1/exam-attempts/{id}/answers", ...)`
   - `post("/api/v1/exam-attempts/{id}/submit", ...)`
2. 请求体解析：`BaseJsonServlet` + `Json.MAPPER` 反序列化为 `ExamDtos.SaveAnswersRequest`。
3. 身份：`AuthFilter` 校验 JWT 后写入 `CurrentAuth`，Servlet 只使用 `ctx.userId()`，不读取客户端 user_id。
4. Service：`ExamService.saveAnswers(...)`、`ExamService.submitAttempt(...)`。

## 7. 服务端如何评分并写入 MySQL

文件：`server-java/src/main/java/com/zhixing/smartlearning/service/ExamService.java`

1. `submitAttempt`：
   - `markAttemptExpiredIfNeeded` 处理超时；
   - `gradeObjective(connection, attempt)` 遍历 `exam_answers`；
   - `isCorrect(question, answer)` 按题型判分：
     - `single/judge`：选项键比较；
     - `multiple`：答案 `A,B` 排序去重后与正确键集合比较；
     - `blank`：忽略大小写与首尾空白；
     - `short`：不计客观分，留待教师批阅。
   - `graded = 待批阅主观题数量 == 0`；
   - `ExamDao.markAttemptSubmitted(...)` 写 `exam_attempts`（状态、分数、提交时间）。
2. 主观题批阅：`ExamService.gradeAttempt(...)` → `ExamDao.gradeSubjectiveAnswer`，
   之后 `updateAttemptScores` 重算 `total_score`。
3. 正式卷发布：`ExamDao.releaseResult(...)` 置 `result_released=1`，
   学生 `GET /exam-attempts/{id}/result` 才返回成绩。
4. 写库细节：`dao/ExamDao.java` 的 `saveAnswer`、`markAttemptSubmitted`、
   `updateAnswerGrade`、`updateAttemptScores`。

## 8. Android 如何接收最终成绩并更新界面

1. `StudyRepository.getExamResult` → `GET /api/v1/exam-attempts/{id}/result`。
2. `AttemptResultDto.toResult()` 映射为 `ExamResult`（分数、是否发布、逐题解析）。
3. `ExamTakingScreen` 将结果写入 `submission` 状态，`AlertDialog` 展示：
   - 未发布 → 「已提交，成绩待教师发布」；
   - 主观题未批完 → 「已提交，主观题待教师批阅」；
   - 已出分 → 「本次得分 X 分（满分 Y 分）」。
4. 成绩中心：`ScoreCenterScreen` → `GET /api/v1/scores`；
   `score` 为 null 时显示「待批阅」，平均分只统计已出分记录。

## 9. 关键测试证据

- 后端 `StudentBusinessApiTest`：取题不含答案、非法选项 `40013`、重复交卷 `40905`、正式卷 `40014`、越权 `40301`。
- Android 单测：59 项通过。
- 真实环境：练习卷 5 题作答 → 交卷 → 客观题 40 分 → 成绩查询成功；
  正式卷交卷后结果接口返回 `40014`。

---

# 附：本次师生双端集成答辩要点

## A. 三分钟陈述（可直接照读）

**问题**：项目原本是两条平行线——学生端 `4073807` 已能跑通课程、考试、社区；教师端 `f576459` 只做了界面，页面数据全来自 `MockTeacherRepository`。结果是“老师做什么，学生都看不到”，系统不具备真实业务价值。

**做法**：先把两条线合成一条分支（线性历史，快进合并，无冲突），再把 Mock 逐层换成真实链路：

1. **数据库补齐**：仓库缺 V003（学生商城/社区），教师题库又缺 `questions.enabled`，导致题库接口 500。补 V003，并新增可重复执行的 V004；改库前先 mysqldump 备份。
2. **后端补齐教师能力**：新增 `TeacherInsightDao`，工作台统计、题库、考试与答卷、学情、讨论、资源下架全部落成 SQL，且所有查询以 `teacher_id` 为边界。
3. **客户端去 Mock**：新增 `TeacherRepository`，7 个教师页面统一切换；新增批阅弹窗，客观题只读、主观题录入、可一键发布。
4. **打通闭环**：教师建题建卷发布 → 学生从首页待办直达考试作答 → 教师批阅 → 发布成绩 → 学生看逐题解析。

**结果**：63 个后端单测全绿，接口闭环 11 步全通过，14 个 UI 用例 12 通过、2 个因外部服务未启动未执行；修掉 12 个缺陷，其中 6 个属于“会让学生看到错误结果”的严重问题。直播与 AI 标为“未验证”，不冒充通过。

## B. 三个值得讲的设计决策

**① 软删除而不是物理删除**
讨论、资料被教师删除后，学生历史记录不应凭空消失，也需要审计。因此用 `discussions.deleted`、`course_resources.withdrawn` 标记，查询侧统一过滤。

**② 成绩发布用考试级开关**
`exams.result_released` 让“批阅”和“公布”解耦：可以批完所有卷子再统一公布；学生查成绩时服务端校验，未发布返回 40014，前端展示“成绩尚未发布”。

**③ `total_score` 允许 NULL**
未批阅若写 0，两端都会显示 0 分，属于事实错误。约定：未批阅 `graded=0`、`total_score=NULL`；展示层必须区分“0 分”和“待批阅”。这条约定直接修掉了“待批阅显示 0/100”的缺陷。

## C. 预判提问

| 问题 | 回答要点 |
| --- | --- |
| 怎么保证教师看不到别人的课？ | 所有教师 SQL 带 `teacher_id`，参数取自令牌而非请求体；改/删前校验归属；单测含越权用例 |
| Mock 换真实接口怎么保证 UI 没坏？ | 保持 Repository 方法与模型签名不变，只换依赖来源；`compileDebugKotlin` 通过后逐屏点测并留截图 |
| 为什么合并没冲突？ | `4073807` 是 `f576459` 的祖先，历史线性，属快进合并 |
| 未批阅总分 NULL 会不会算错统计？ | 均分只统计 `graded=1`；未发布时学生端不展示分数；展示层用“待批阅”文案 |
| 为什么要拦重复题目？ | 同题两次会重复计分且学生重复作答，属数据错误；改 400 业务提示而非 500 |
| 迁移为什么必须幂等？ | `init-db.ps1` 每次启动都重跑全部迁移；V004 用 `information_schema` 判存在再 `ALTER` |
| 成绩发布是即时还是批量？ | 两种都支持：批阅时勾选即时发布，或考试列表“发布成绩”批量公布 |
| 直播为什么没做通？ | 依赖独立 `server-live`（8081）与 Zego 凭证，本机未配置；能读场次但开播/连麦未验证 |
| 怎么证明闭环真实？ | 接口返回 `score=70, result_released=true`；界面截图有“待批阅·客观题 50”“70/100”“成绩报告 70 分”，两者对得上 |
| 上线还差什么？ | 密钥外置、补 lint/单测接 CI、直播与 AI 跑通或隐藏入口、清理测试数据、补边界用例 |
| 核心改动文件？ | 后端：`TeacherInsightDao`(新增)、`TeacherService`、`TeacherDtos`、`BusinessApiServlet`、`ExamDtos`、`Tx`、V004；客户端：`TeacherRepository`(新增)、`TeacherGradeDialog`(新增)、`TeacherApi`、`Teacher.kt`、7 个教师页、`StudentHomeScreens`、`StudentShell`、`AppPreferences` |

## D. 演示脚本（8 分钟）

| 时间 | 动作 | 讲解点 |
| --- | --- | --- |
| 0:00 | 学生首页 | 数据来自后端 |
| 0:30 | 待办“参加《自动验收考试》” | 待办按类型分流，考试直达 |
| 1:00 | 考前须知 → 开始考试 | 时长/题量/次数由服务端下发校验 |
| 2:00 | 答题、交卷 | 客观即时判分；未发布提示 |
| 3:00 | 教师端考试管理 | 7 场考试、提交人数、状态 |
| 3:40 | 查看成绩 | 时间已本地化；显示“待批阅·客观题 50” |
| 4:30 | 批阅给 20 分并保存 | 客观只读、主观可改、含参考答案 |
| 5:30 | 发布成绩 → 学生看成绩 | 70 分 + 逐题解析 |
| 6:30 | 讨论管理 | 学生提问 → 教师回复 → PENDING→REPLIED |
| 7:00 | 学情页 | 进度按观看比例，与首页一致 |
| 7:30 | 收尾 | 明确直播/AI 未验证 |

