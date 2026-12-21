# 知行课堂 SmartLearning 数据库设计说明

- 数据库：MySQL 8.4.8，字符集 `utf8mb4`，库名 `smartlearning`
- 应用账号：`smartlearning_app`（只授予业务库 DML 权限）
- 迁移方式：`server-java/database/schema.sql` + `database/migrations/V00x__*.sql`，由 `scripts/init-db.ps1` 按序执行并记录到 `schema_migrations`
- 当前迁移版本：V001（认证）→ V002（学生业务）→ V003（学生商城/社区）→ V004（教师题库 `enabled` 列）
- 表数量：44 张（含迁移元数据表）
- 种子数据：`server-java/database/seed.sql`，全部使用 `WHERE NOT EXISTS`，可重复执行

---

## 1. 迁移与备份

| 版本 | 内容 | 说明 |
| --- | --- | --- |
| schema.sql | 认证基础表 | 仅 `CREATE TABLE IF NOT EXISTS` |
| V001 | 认证与用户表 | 幂等 |
| V002 | 学生端 27 张业务表（课程、课时、考试、讨论、笔记等） | 幂等 |
| V003 | 学生商城、订单、社区、AI 会话 | 仓库中原未应用，本次补齐 |
| V004 | `questions.enabled` 列 | 经 `information_schema` 判断后 `ALTER`，可重复执行 |

集成前已备份：`D:\AndroidProjects\_db_backup\smartlearning_before_integration.sql`（mysqldump，93 KB）。

编码注意：PowerShell 管道把 SQL 喂给 mysql 会按本机代码页重编码，中文变 `?`。`init-db.ps1` 已改为 `cmd /c ... < file.sql` 并统一 `--default-character-set=utf8mb4`。

---

## 2. 实体关系概览

```
users(teacher) ──< courses ──< course_chapters ──< course_lessons ──< videos
                     │                 │                 └──< course_resources
                     │                 └──< learning_progress >── users(student)
                     ├──< course_enrollments >── users(student)
                     ├──< questions ──< question_options
                     ├──< exams ──< exam_questions >── questions
                     │        └──< exam_attempts ──< exam_answers
                     └──< discussions ──< discussion_replies
```

数据边界原则：**教师只能看到 `courses.teacher_id = 自己` 的课程及其下属数据**；学生只能看到已选课程与其本人答卷/进度。所有教师端 SQL 都带 `teacher_id` 条件，服务层不依赖前端传参判定归属。

---

## 3. 核心表结构

### 3.1 users（用户）

| 列 | 类型 | 约束/说明 |
| --- | --- | --- |
| id | bigint | PK, auto_increment |
| username | varchar | 唯一，登录名 |
| display_name | varchar | 展示名 |
| email | varchar | 唯一，用于验证码 |
| password_hash | varchar | BCrypt |
| role | varchar | `student` / `teacher` / `admin` |
| email_verified_at | datetime | 可空 |
| avatar_url | varchar | 可空 |
| is_active | tinyint(1) | 停用标记 |
| created_at / updated_at | datetime | — |

### 3.2 courses（课程）

| 列 | 说明 |
| --- | --- |
| id / category_id / teacher_id | 主键 / 分类 / 授课教师（数据边界字段） |
| title / summary | 标题 / 简介 |
| course_type | `video` / `live` / `mixed` |
| price | 价格（分为单位） |
| cover_url / cover_img | 封面 |
| objectives / target_audience / difficulty | 教学目标 / 人群 / 难度 |
| status | `draft` / `published` / `offline` |
| popularity / published_at | 热度 / 发布时间 |

### 3.3 course_chapters / course_lessons

| 表 | 关键列 |
| --- | --- |
| course_chapters | `course_id`、`title`、`sort_order` |
| course_lessons | `chapter_id`、`course_id`（冗余便于按课程统计）、`title`、`video_url`、`duration_seconds`、`sort_order`、`is_preview` |

`course_lessons.course_id` 冗余是为避免统计时多一次 join，写入时由服务端同时维护。

### 3.4 questions（题库）

| 列 | 说明 |
| --- | --- |
| course_id / teacher_id | 归属课程与出题教师 |
| question_type | `single` / `multiple` / `judge` / `blank` / `short` |
| stem | 题干 |
| analysis | 解析 |
| knowledge_tag | 知识点标签 |
| score | 默认分值 |
| enabled | 是否启用（V004 新增；停用题目不可再入卷） |

### 3.5 question_options（选项）

| 列 | 说明 |
| --- | --- |
| question_id | 所属题目 |
| option_key | `A`/`B`/`C`/`D`，**判分依据** |
| content | 选项文本 |
| is_correct | 是否正确 |
| sort_order | 展示顺序 |

约定：填空/简答题的**参考答案**以 `option_key='REFERENCE'`、`content=参考答案` 存于本表；接口层对这类题型不返回 `options`，而返回 `answer_key`，避免前端把参考答案显示成“A. …”。

### 3.6 exams（考试）

| 列 | 说明 |
| --- | --- |
| course_id / teacher_id | 归属 |
| title / description | 标题 / 说明 |
| exam_type | `formal`（正式）/ `practice`（练习） |
| duration_minutes | 时长 |
| total_score / pass_score | 满分 / 及格线 |
| max_attempts | 允许作答次数 |
| status | `draft` / `published` / `closed` |
| result_released | 成绩是否已向学生公开（**唯一发布开关**） |
| start_at / end_at | 时间窗（UTC 存储，服务端校验） |

### 3.7 exam_questions（试卷题目）

| 列 | 说明 |
| --- | --- |
| exam_id / question_id | 组合需唯一（服务层校验，重复返回 400） |
| sort_order | 题序 |
| score | 该题在本卷中的分值（覆盖题目默分值） |

### 3.8 exam_attempts（答卷）

| 列 | 说明 |
| --- | --- |
| exam_id / student_id / attempt_no | 同学生同考试的作答序号 |
| status | `in_progress` / `submitted` / `expired` |
| started_at / deadline_at / submitted_at | 时间线，`deadline_at = started_at + duration` |
| objective_score | 客观题自动得分 |
| subjective_score | 主观题人工得分（未批阅为 NULL） |
| total_score | 总分（未批阅为 NULL，**不能用 0 代替**） |
| graded | 是否批阅完成 |

> 前端展示规则：`graded=0` 必须显示“待批阅”，不得把 NULL 当 0 分展示。该规则已在客户端落实。

### 3.9 exam_answers（作答明细）

| 列 | 说明 |
| --- | --- |
| attempt_id / question_id | 唯一定位一题一答 |
| answer_text | 学生答案（选择题为选项 key，判断题为“正确/错误”，主观题为文本） |
| is_correct | 客观题判分结果 |
| score | 该题得分 |
| graded | 该题是否已判 |

### 3.10 learning_progress（学习进度）

| 列 | 说明 |
| --- | --- |
| student_id / course_id / lesson_id | 定位 |
| position_seconds | 上次播放位置（用于“继续学习”） |
| watched_seconds / duration_seconds | 已看时长 / 总时长，用于计算进度百分比 |
| completed | 是否看完 |
| last_studied_at | 最近学习时间 |

教师端“课程进度”= 对每课时取 `completed ? 1 : min(1, watched/duration)`，再对全部课时取平均，与学生端“继续学习”口径一致。

### 3.11 discussions / discussion_replies

| 表 | 关键列 |
| --- | --- |
| discussions | `course_id`、`author_id`、`category`、`content`、`reply_count`、`like_count`、`deleted`（软删除） |
| discussion_replies | `discussion_id`、`author_id`、`content`、`like_count`、`deleted` |

教师“下架/删除讨论”复用软删除（`deleted=1`），不物理删除，保留审计痕迹。

### 3.12 course_resources（课程资料）

| 列 | 说明 |
| --- | --- |
| course_id / lesson_id | 归属（lesson_id 可空表示课程级资料） |
| title / file_url / file_type / size_bytes | 文件信息 |
| required | 是否必读 |
| withdrawn | 是否已下架 |

教师删除资料采用 `withdrawn=1`，学生端列表过滤。

### 3.13 videos（课时视频）

| 列 | 说明 |
| --- | --- |
| lesson_id / course_id | 归属 |
| original_name / storage_path | 原始名与存储相对路径 |
| file_size / duration_seconds / md5_hash | 文件属性，md5 用于秒传去重 |
| status | 上传/转码状态 |
| uploaded_by | 上传者 |

---

## 4. 索引与约束（现状）

| 表 | 索引/约束 | 用途 |
| --- | --- | --- |
| users | `uk_username`、`uk_email` | 登录与验证码 |
| course_enrollments | `(course_id, student_id)` 唯一 | 防重复选课 |
| exam_attempts | `exam_id`、`student_id` 索引 | 教师查提交、学生查成绩 |
| exam_answers | `(attempt_id, question_id)` 唯一 | 一题一答，避免重复写入 |
| learning_progress | `(student_id, lesson_id)` 唯一 | 进度 upsert |
| questions / exams | `course_id`、`teacher_id` 索引 | 教师端列表 |
| discussions | `course_id`、`deleted` 索引 | 讨论列表过滤 |

---

## 5. 数据一致性与事务

1. **建卷**：校验题目归属课程、未停用、不重复，然后在一个事务内写 `exams` + `exam_questions`。
2. **交卷**：事务内写 `exam_answers` → 计算 `objective_score` → 更新 `exam_attempts.status/submitted_at`。
3. **批阅**：事务内按 `question_id` 反查 `answer_id` 写分 → 汇总 `subjective_score` 与 `total_score` → `graded=1` → 按需置 `exams.result_released=1`。
4. **发布成绩**：仅更新 `exams.result_released`，学生端据此决定成绩报告是否可见。
5. 所有跨表写操作经 `Tx` 包装，异常回滚并输出 `SQLState` 与原始 message。

---

## 6. 已知数据问题

1. 库中残留验收测试数据（`自动验收考试*`、`自动验收题*`、1 条讨论），清理脚本见 `SYSTEM_ACCEPTANCE.md` 附录。
2. `live_sessions` 当前为空，直播链路未产生真实数据。
3. `student_profiles`、`user_interests`、`favorites` 为空，学生画像相关功能尚无数据支撑。
