# 教师端接入指南

学生端后端已经包含教师端所需的服务端能力，教师端 Android 只需复用同一套认证、网络层与 DTO。

## 1. 可直接复用的服务端能力

| 场景 | 接口 | 说明 |
| --- | --- | --- |
| 创建课程 | `POST /api/v1/teacher/courses` | `role=teacher`；返回课程 ID |
| 发布课程 | `POST /api/v1/teacher/courses/{id}/publish` | 仅课程所有者（`40303`） |
| 添加章节 | `POST /api/v1/teacher/courses/{id}/chapters` | |
| 添加课时 | `POST /api/v1/teacher/chapters/{id}/lessons` | 视频地址、时长、是否试看 |
| 上传/登记资料 | `POST /api/v1/teacher/resources` | 文件本体需另设静态存储，接口登记 URL |
| 录入试题 | `POST /api/v1/teacher/questions` | 支持五种题型与选项正误 |
| 创建考试 | `POST /api/v1/teacher/exams` | `exam_type=practice\|formal`、次数、时限 |
| 发布考试 | `POST /api/v1/teacher/exams/{id}/publish` | |
| 发布成绩 | `POST /api/v1/teacher/exams/{id}/release` | 正式卷发布后学生才能查结果 |
| 查看答卷 | `GET /api/v1/teacher/attempts/{id}` | 含学生答案与客观题判定 |
| 批阅主观题 | `POST /api/v1/teacher/attempts/{id}/grade` | 按题给分，重算 `total_score` |
| 发布公告 | `POST /api/v1/teacher/announcements` | `course_id` 可空（全站） |
| 创建直播 | `POST /api/v1/teacher/live-sessions` | 写入 `stream_url`（MediaMTX/RTMP） |
| 开始/结束直播 | `POST /api/v1/teacher/live-sessions/{id}/start\|end` | 学生端状态随之变化 |

实现：`service/TeacherService.java`、`dao/CourseDao.java`、`dao/ExamDao.java`、`dao/PortalDao.java`，
路由在 `servlet/BusinessApiServlet.java`。

## 2. 教师端 Android 接入建议

1. 复用 `data/auth/`、`data/session/`、`data/network/ApiClientFactory`；
2. 新增 `TeacherApi`（Retrofit）并在 `StudentServiceLocator` 同级增加 `TeacherServiceLocator`，
   或直接复用同一个 Retrofit 实例；
3. 角色判断以服务端返回的 `role` 为准，客户端不提供越权入口；
4. 教师端同样禁止硬编码密钥；AI Key 与数据库密码只在后端配置。

## 3. 业务规则（必须保持一致）

- 课程/考试所有权：`teacher_id` 必须等于当前登录教师，否则 `40303`；
- 正式卷：学生交卷后 `result_released=0`，教师批阅并调用 release 后学生才能看到成绩；
- 主观题：`exam_answers.score` 未填写时，学生端 `total_score=null`，成绩中心显示「待批阅」；
- 公告：`course_id=null` 为全站公告，否则仅该课程学生可见；
- 直播：`stream_url` 为空或推流未启动时，学生播放失败必须如实提示，不得前端伪造画面。

## 4. 前端页面边界

学生端已使用 `ui/student/**`；教师端页面请放在 `ui/teacher/**`，
共享组件放在 `ui/components/**`。不要修改学生端页面的字段命名与导航契约。

## 5. 需要队友确认的事项

- 视频/资料文件的实际存储方案（本地静态目录、对象存储或 CDN）；
- 直播服务地址与推流鉴权方式；
- 教师端 UI 设计稿确认后，再实现与现有学生端一致的加载/错误/空态组件。
