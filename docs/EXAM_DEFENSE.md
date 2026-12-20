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
