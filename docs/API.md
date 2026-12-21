# 知行课堂 SmartLearning 后端 API 文档

- 服务地址（本地）：`http://127.0.0.1:8080`
- 统一前缀：`/api/v1`
- 协议：HTTP/JSON，UTF-8
- 鉴权：`Authorization: Bearer <access_token>`
- 实现：Java Servlet + HikariCP + MySQL 8，全部路由由 `BusinessApiServlet` 分发（共 95 条路径模式）

---

## 1. 通用约定

### 1.1 成功响应

```json
{ "data": { }, "message": "ok" }
```

列表统一为 `{ "items": [ ... ], "total": 12, "page": 1 }` 结构（部分旧接口直接返回数组）。

### 1.2 错误响应

```json
{ "code": 40014, "message": "正式考试成绩尚未发布", "detail": null }
```

| code | 含义 |
| --- | --- |
| 40001 | 参数错误（缺字段、格式非法） |
| 40002 | 状态不允许（如未发布考试不能作答） |
| 40012 | 重复加入/重复提交 |
| 40014 | 资源未发布或不可见 |
| 40101 | 未登录 |
| 40102 | 令牌无效或过期 |
| 40301 | 无权访问该资源 |
| 40401 | 资源不存在 |
| 50001 | 服务端异常 |

### 1.3 时间

请求与响应时间均为 ISO-8601 UTC（`2026-12-21T08:37:25Z`）；客户端负责转本地时间展示。

---

## 2. 认证

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/auth/register` | 注册（邮箱验证码） |
| POST | `/auth/email-code` | 发送邮箱验证码 |
| POST | `/auth/login/password` | 账号密码登录 |
| POST | `/auth/login/code` | 验证码登录 |
| POST | `/auth/refresh` | 刷新令牌 |
| POST | `/auth/logout` | 退出登录 |

登录请求：

```json
{ "identifier": "demo_student", "password": "Student123456" }
```

登录响应（字段名为下划线风格）：

```json
{ "access_token": "...", "refresh_token": "...", "expires_in": 7200,
  "user": { "id": 2, "display_name": "演示学生", "role": "student" } }
```

> 注意：令牌字段是 `access_token`，不是 `accessToken`；标识字段是 `identifier`，不是 `username`。

---

## 3. 学生端接口

### 3.1 首页与待办

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/home` | 首页聚合：今日学习时长、待办数、课程卡、公告 |
| GET | `/todos/{todoId}` | 待办详情；考试类待办的 `id` 即 `exam_id` |

### 3.2 课程与学习

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/course-categories` | 课程分类 |
| GET | `/courses` | 课程列表（支持分类、关键词、分页） |
| GET | `/courses/{id}` | 课程详情 |
| GET | `/courses/{id}/chapters` | 章节 + 课时树 |
| POST | `/courses/{id}/enroll` | 选课 |
| GET | `/courses/{id}/enrollment` | 选课状态 |
| POST | `/courses/{id}/order` | 下单 |
| POST | `/courses/{id}/subscribe` | 订阅更新 |
| GET | `/courses/{id}/reviews` | 评价列表 |
| GET | `/courses/{id}/resources` | 课程资料 |
| POST | `/courses/{courseId}/resources/{resourceId}/complete` | 标记资料已读 |
| GET | `/courses/recommendations` | 推荐课程 |
| GET | `/my/courses` | 我的课程 |
| GET | `/lessons/{id}` | 课时详情（含视频地址、字幕） |
| PUT | `/lessons/{id}/progress` | 上报观看进度（`watched_seconds`、`completed`） |
| GET | `/live-sessions` | 直播列表 |
| GET | `/live-sessions/{id}` | 直播详情 |

### 3.3 考试

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/exams` | 可参加/已参加考试列表 |
| GET | `/exams/{id}` | 考试详情（题量、总分、时限、剩余次数） |
| POST | `/exams/{id}/start` | 开始考试，返回 attempt（服务端校验时间窗与次数） |
| GET | `/exam-attempts/{id}` | 作答中的答卷（含已保存答案） |
| PUT | `/exam-attempts/{id}/answers` | 保存答案 |
| POST | `/exam-attempts/{id}/submit` | 交卷，客观题自动判分 |
| GET | `/exam-attempts/{id}/result` | 成绩报告（未发布返回 40014） |
| POST | `/exam-attempts/{id}/risk-events` | 上报切屏等风险事件 |

保存答案：

```json
{ "answers": [ { "question_id": 14, "answer": "A" },
               { "question_id": 15, "answer": "SYN 同步序号" } ] }
```

成绩报告响应：

```json
{ "attempt_id": 10, "exam_title": "自动验收考试", "total_score": 100, "pass_score": 60,
  "score": 70, "objective_score": 50, "subjective_score": 20,
  "graded": true, "result_released": true,
  "questions": [ { "question_id": 14, "question_type": "single",
                   "my_answer": "A", "correct_answer": "A. 80",
                   "correct": true, "analysis": "HTTP 默认 80 端口", "my_score": 50 } ] }
```

### 3.4 社区、笔记、错题、AI

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET/POST | `/discussions` | 讨论列表 / 发帖 |
| GET/DELETE | `/discussions/{id}` | 讨论详情 / 删除（教师复用于“下架”） |
| POST | `/discussions/{id}/like` | 点赞 |
| GET/POST | `/discussions/{id}/replies` | 回复列表 / 回复 |
| DELETE | `/discussion-replies/{id}` | 删除回复 |
| GET/POST | `/notes` | 学习笔记 |
| GET/PUT/DELETE | `/notes/{id}` | 笔记详情 / 修改 / 删除 |
| POST | `/notes/{id}/like` | 笔记点赞 |
| GET/POST | `/notes/{id}/comments` | 笔记评论 |
| GET | `/wrong-questions` | 错题本 |
| POST | `/ai/chat` | AI 助教提问 |
| GET | `/ai/conversations/{id}` | 会话历史 |
| POST | `/ai/chapters/{id}/summary` | 章节 AI 摘要 |
| GET | `/ai/videos/{id}/knowledge` | 视频知识点 |
| POST | `/ai/wrong-questions/{id}/analysis` | 错题 AI 解析 |
| GET | `/analytics/overview` | 学情概览 |
| GET | `/analytics/courses/{id}` | 单课学情 |
| GET | `/analytics/footprint` | 学习足迹 |
| GET | `/scores` | 成绩列表 |
| GET | `/feed/recommend` | 推荐流 |
| GET | `/profile` / `PUT /profile` | 个人资料 |
| PUT | `/profile/interests` | 兴趣标签 |

---

## 4. 教师端接口

所有教师接口均要求 `role=teacher`，并以当前教师 `teacher_id` 为其课程数据的唯一边界。

### 4.1 工作台与学情

| 方法 | 路径 | 关键参数 | 返回要点 |
| --- | --- | --- | --- |
| GET | `/teacher/dashboard` | — | `course_count`、`student_count`、`exam_count`、`live_count`、`pending_discussion_count`、近期课程 |
| GET | `/teacher/students` | `course_id`（可选） | 学生姓名、课程、进度百分比、平均分、最近学习时间 |

### 4.2 课程建设

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET/POST | `/teacher/courses` | 我的课程 / 新建课程 |
| GET/PUT/DELETE | `/teacher/courses/{id}` | 详情 / 修改 / 删除 |
| POST | `/teacher/courses/{id}/publish` | 发布课程 |
| POST | `/teacher/courses/{id}/unpublish` | 下架课程 |
| GET/POST | `/teacher/courses/{id}/chapters` | 章节列表 / 新建章节 |
| PUT/DELETE | `/teacher/chapters/{id}` | 修改 / 删除章节 |
| POST | `/teacher/chapters/{id}/move` | 章节排序 |
| POST | `/teacher/chapters/{id}/lessons` | 新建课时 |
| PUT/DELETE | `/teacher/lessons/{id}` | 修改 / 删除课时 |
| POST | `/teacher/lessons/{id}/move` | 课时排序 |
| GET/POST | `/teacher/lessons/{id}/videos` | 课时视频列表 / 绑定 |
| POST | `/teacher/lessons/{id}/videos/upload` | 上传视频 |
| POST | `/teacher/lessons/{id}/videos/import` | 导入外部视频 |
| GET/PUT/DELETE | `/teacher/videos/{id}` | 视频详情 / 修改 / 删除 |
| GET/POST | `/teacher/resources` | 资料列表 / 新建 |
| POST | `/teacher/resources/upload` | 上传资料 |
| DELETE | `/teacher/resources/{id}` | 删除（下架）资料 |
| GET/POST | `/teacher/announcements` | 公告列表 / 发布公告 |

### 4.3 题库

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/teacher/questions?course_id=` | 题库列表（含选项、答案、解析、启用状态） |
| POST | `/teacher/questions` | 新建题目 |
| PUT | `/teacher/questions/{id}` | 修改题目 |
| DELETE | `/teacher/questions/{id}` | 删除题目 |
| POST | `/teacher/questions/{id}/enabled` | 启用 / 停用 |

新建单选题：

```json
{ "course_id": 8, "question_type": "single",
  "stem": "HTTP 默认端口是？", "analysis": "HTTP 默认 80 端口",
  "knowledge_tag": "计算机网络", "score": 50,
  "options": [ { "key": "A", "content": "80", "correct": true },
               { "key": "B", "content": "443", "correct": false } ] }
```

新建填空题/简答题：不传 `options`，参考答案放 `answer_key`（服务端内部存为 `question_options.key='REFERENCE'`）。

`question_type` 取值：`single` | `multiple` | `judge` | `blank` | `short`。

### 4.4 考试与阅卷

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/teacher/exams` | 考试列表（含答卷摘要） |
| POST | `/teacher/exams` | 新建考试 |
| GET | `/teacher/exams/{id}` | 考试详情 |
| POST | `/teacher/exams/{id}/publish` | 发布（至少 1 题） |
| POST | `/teacher/exams/{id}/unpublish` | 撤回为草稿 |
| POST | `/teacher/exams/{id}/release` | 发布成绩（学生可见） |
| GET | `/teacher/attempts/{id}` | 答卷详情（逐题学生答案、参考答案、系统判分） |
| POST | `/teacher/attempts/{id}/grade` | 提交主观题评分，可选立即发布 |

新建考试：

```json
{ "course_id": 8, "title": "期末考试", "exam_type": "formal",
  "duration_minutes": 20, "total_score": 100, "pass_score": 60,
  "start_at": "2026-12-20T00:00:00Z", "end_at": "2026-12-31T00:00:00Z",
  "questions": [ { "question_id": 14, "score": 50 },
                 { "question_id": 15, "score": 50 } ] }
```

同一 `question_id` 重复出现返回 400：「同一道题目不能重复加入考试」。

批阅：

```json
{ "answers": [ { "question_id": 15, "score": 20 } ],
  "release_result": true }
```

响应要点：`{"total_score":70,"objective_score":50,"subjective_score":20,"graded":true,"result_released":true}`。

### 4.5 讨论与直播

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/teacher/discussions?course_id=` | 讨论列表（`PENDING` / `REPLIED`） |
| GET | `/teacher/live-sessions` | 我的直播场次 |
| POST | `/teacher/live-sessions/{id}/start` | 开播（依赖 server-live） |
| POST | `/teacher/live-sessions/{id}/end` | 结束直播 |

---

## 5. 运维接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/health` | 服务存活 |
| GET | `/health/db` | 数据库连通性 |

## 6. 调试建议

1. 401：先确认用 `/auth/login/password` 且取 `access_token`。
2. 400 带中文提示：属于业务校验，客户端应直接展示 `message`。
3. 时间相关异常：确认 `startAt/endAt` 采用 ISO-8601 且带 `Z` 或时区偏移。
4. 阅卷时 `questionId` 必须属于该 attempt 的试卷，否则返回 404。
