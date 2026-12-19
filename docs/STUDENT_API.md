# 学生端 API 契约

- Base URL：`http://<host>:8080/`，接口前缀 `/api/v1`
- 鉴权：除公开认证接口外，全部要求 `Authorization: Bearer <access_token>`
- 响应：JSON；业务错误结构 `{"code": 40001, "message": "...", "detail": null}`
- 路由实现：`server-java/src/main/java/com/zhixing/smartlearning/servlet/BusinessApiServlet.java`
- DTO：`server-java/src/main/java/com/zhixing/smartlearning/dto/business/`
- Android 调用：`app/src/main/java/com/zhixing/smartlearning/data/remote/StudentApi.kt`

## 1. 课程

| 方法 | 路径 | 参数 | 说明 | 权限 |
| --- | --- | --- | --- | --- |
| GET | `/course-categories` | — | 课程分类 | 登录 |
| GET | `/courses` | `keyword`、`category_id`、`sort=latest\|hot`、`page`、`page_size` | 课程分页，返回 `items/has_more/page/total` | 登录 |
| GET | `/courses/recommendations` | `limit` | 推荐课程（排除已订阅、按兴趣/热度） | 登录 |
| GET | `/courses/{id}` | — | 课程详情（含 `subscribed`） | 登录 |
| GET | `/courses/{id}/chapters` | — | 章节 + 课时（含 `completed`） | 登录 |
| GET | `/courses/{id}/enrollment` | — | 订阅状态 | 登录 |
| POST | `/courses/{id}/enroll` | — | 订阅（幂等） | 登录 |
| GET | `/courses/{id}/resources` | — | 课程资料列表 | 已订阅 |
| POST | `/courses/{courseId}/resources/{resourceId}/complete` | — | 标记资料已完成 | 已订阅 |
| GET | `/my/courses` | — | 我的课程（进度、最近学习） | 登录 |

## 2. 视频与进度

| 方法 | 路径 | 参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/lessons/{id}` | — | 课时详情：视频地址、时长、资料、上次位置、上下课时 |
| GET | `/lessons/{id}/progress` | — | 服务端进度 |
| POST | `/lessons/{id}/progress` | `position_seconds`、`watched_seconds`、`duration_seconds`、`segments[{start_second,end_second}]` | 上报进度；服务端按区间并集计算完成 |

权限：仅已订阅学生，否则 `40302`。

## 3. 首页 / 待办 / 公告

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/home` | 统计、继续学习、待办（最多 5）、公告、推荐 |
| GET | `/todos/{todoId}` | 待办详情（考试/视频待办 ID） |
| GET | `/announcements` | 公告列表 |
| GET | `/announcements/{id}` | 公告详情 |

## 4. 考试

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/exams` | 考试列表，可按 `course_id` 过滤；`status=available\|completed` |
| GET | `/exams/{id}` | 考试详情（不含题目） |
| POST | `/exams/{id}/start` | 开始/恢复答卷，返回题目与 `deadline_at`、`saved_answers` |
| GET | `/exam-attempts/{id}` | 恢复答卷 |
| PUT | `/exam-attempts/{id}/answers` | 保存答案 `{answers:[{question_id,answer}]}` |
| POST | `/exam-attempts/{id}/submit` | 交卷并即时判客观题 |
| GET | `/exam-attempts/{id}/result` | 答卷结果（未发布返回 `40014`） |
| GET | `/scores` | 成绩记录（未批阅 `score` 为 null） |
| GET | `/wrong-questions` | 错题及解析 |

题型 `question_type`：`single`、`multiple`、`judge`、`blank`、`short`。
答案格式：单选/判断/填空/简答为字符串；多选为逗号分隔的选项键（如 `A,B`）。

考试错误码：

| 码 | 含义 |
| --- | --- |
| 40011 | 考试不可用（未发布/不在时间窗） |
| 40012 | 答卷已关闭 |
| 40013 | 答案不合法 |
| 40014 | 成绩未发布 |
| 40905 | 重复交卷 |
| 40906 | 超过作答次数 |
| 40302 | 未订阅课程 |

## 5. 讨论

| 方法 | 路径 | 参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/discussions` | `course_id`（必填）、`category`、`keyword`、`sort` | 帖子列表（含 `liked/mine`） |
| POST | `/discussions` | `{course_id,content,category}` | 发帖（需已订阅） |
| GET | `/discussions/{id}` | `course_id` | 帖子详情 |
| DELETE | `/discussions/{id}` | `course_id` | 仅作者/教师可删 |
| GET | `/discussions/{id}/replies` | `course_id` | 回复列表 |
| POST | `/discussions/{id}/replies` | `course_id` + `{content}` | 回复 |
| POST | `/discussions/{id}/like` | `course_id` | 点赞/取消 |
| DELETE | `/discussion-replies/{id}` | `course_id` | 删除回复（作者/教师） |

## 6. 直播与 AI

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/live-sessions` | 直播列表（`course_id` 可选） |
| GET | `/live-sessions/{id}` | 直播详情 |
| POST | `/ai/chat` | `{course_id,lesson_id,conversation_id,message}`；未配置返回 `50301` |
| GET | `/ai/conversations/{id}` | 会话历史 |

## 7. 个人中心与资产

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET/PUT | `/profile` | 资料读取/更新 |
| GET/PUT | `/profile/interests` | 兴趣分类 |
| GET | `/assets/favorites` | 收藏列表 |
| DELETE | `/assets/favorites/{id}` | 取消收藏 |
| GET/POST/PUT/DELETE | `/assets/notes`、`/assets/notes/{id}` | 笔记增删改查 |
| GET | `/assets/posts`、`/assets/posts/{id}` | 我的帖子 |
| GET | `/assets/learning-records` | 学习记录 |
| GET | `/analytics/overview` | `period=TODAY\|WEEK\|MONTH\|ALL` |
| GET | `/analytics/footprint` | `course_id` 可选；足迹与课程筛选项 |
| GET | `/analytics/courses/{id}` | `period`；单课学情 |

## 8. 教师端接口（本次同时提供，供队友接入）

`POST /teacher/courses`、`/teacher/courses/{id}/publish`、`/teacher/courses/{id}/chapters`、
`/teacher/chapters/{id}/lessons`、`/teacher/resources`、`/teacher/questions`、
`/teacher/exams`、`/teacher/exams/{id}/publish`、`/teacher/exams/{id}/release`、
`GET /teacher/attempts/{id}`、`POST /teacher/attempts/{id}/grade`、
`POST /teacher/announcements`、`POST /teacher/live-sessions`、
`POST /teacher/live-sessions/{id}/start|end`。

权限：`role=teacher` 且只能操作自己创建的课程/考试（`40303`）。
