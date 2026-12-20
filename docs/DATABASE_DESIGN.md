# 数据库设计

数据库：MySQL 8.x，库名 `smartlearning`，字符集 `utf8mb4`。
迁移脚本：

- `server-java/database/schema.sql`（认证基础表）
- `server-java/database/migrations/V001__auth_schema.sql`
- `server-java/database/migrations/V002__student_business_schema.sql`（学生端 27 张业务表）
- `server-java/database/seed.sql`（演示课程/题库/考试/公告/直播，全部 `WHERE NOT EXISTS`）

`server-java/scripts/init-db.ps1` 按 schema → migrations → seed 顺序执行；
只使用 `CREATE TABLE IF NOT EXISTS` 与 `INSERT ... WHERE NOT EXISTS`，不 DROP / TRUNCATE / DELETE。

> 编码注意：PowerShell 管道给 mysql 会按本机代码页重新编码，中文会变成 `?`。
> `init-db.ps1` 已改为 `cmd /c ... < file.sql` 原样输入，并统一 `--default-character-set=utf8mb4`。

## 1. 认证表（既有）

`users`、`email_verification_codes`、`auth_sessions`、`schema_migrations`。本次未修改字段。

## 2. 学生端业务表（V002，27 张）

| 表 | 关键字段 | 关系/约束 |
| --- | --- | --- |
| course_categories | name、sort_order | 课程分类 |
| courses | category_id、teacher_id、title、summary、objectives、difficulty、status、popularity、published_at | → categories、users |
| course_chapters | course_id、title、sort_order | → courses（CASCADE） |
| course_lessons | course_id、chapter_id、title、video_url、duration_seconds、is_preview | → courses、course_chapters |
| course_resources | course_id、title、file_url、file_type、required | → courses |
| course_enrollments | course_id、student_id、enrolled_at | UNIQUE(course_id, student_id) |
| learning_progress | course_id、lesson_id、student_id、position_seconds、watched_seconds、completed | UNIQUE(student_id, lesson_id) |
| learning_sessions | course_id、lesson_id、student_id、started_at、duration_seconds | 学习记录来源 |
| learning_watch_segments | student_id、lesson_id、start_second、end_second | 观看区间，用于并集覆盖率 |
| resource_completion | resource_id、student_id | UNIQUE |
| questions | course_id、teacher_id、question_type、stem、analysis、knowledge_tag、score | 五种题型 |
| question_options | question_id、option_key、content、is_correct、sort_order | UNIQUE(question_id, option_key)；`option_key` 长度 16，容纳 `ANSWER/REFERENCE` |
| exams | course_id、teacher_id、exam_type、duration_minutes、total_score、pass_score、max_attempts、status、result_released、start_at、end_at | |
| exam_questions | exam_id、question_id、sort_order、score | → exams（CASCADE） |
| exam_attempts | exam_id、student_id、status、started_at、deadline_at、submitted_at、objective_score、subjective_score、total_score | UNIQUE(exam_id, student_id, attempt_no) |
| exam_answers | attempt_id、question_id、answer、correct、score、graded | UNIQUE(attempt_id, question_id) |
| discussions | course_id、author_id、content、category、liked_count、reply_count、withdrawn | |
| discussion_replies | discussion_id、author_id、content、withdrawn | → discussions（CASCADE） |
| discussion_likes | discussion_id、user_id | UNIQUE |
| announcements | course_id（可空）、author_id、title、content、published_at | course_id 可空表示全站公告 |
| user_interests | user_id、category_id | UNIQUE |
| live_sessions | course_id、teacher_id、title、start_time、status、stream_url | |
| ai_conversations | user_id、course_id、lesson_id、title | |
| ai_messages | conversation_id、role、content、created_at | → ai_conversations（CASCADE） |
| student_profiles | user_id、nickname、real_name、school、major、student_number、avatar_url | UNIQUE(user_id) |
| favorites | student_id、course_id、title、summary、withdrawn | |
| notes | student_id、course_id、lesson_id（可空）、content、withdrawn | lesson_id ON DELETE SET NULL |

## 3. 关键规则

1. **进度完成**：`learning_watch_segments` 保存闭区间；`LearningDao.coveredSeconds` 合并区间求并集，
   `covered >= duration * LEARNING_COMPLETION_RATIO`（默认 0.9）才置 `completed=1`。
2. **考试判分**：客观题选项 `is_correct`；多选题答案按键排序去重后比较；填空忽略大小写/空白；
   简答题写入 `exam_answers.score` 由教师批阅。
3. **成绩发布**：`exams.result_released=0` 时结果接口拒绝；`total_score` 在主观题未批完时为 null。
4. **超时**：`exam_attempts.deadline_at` 由服务端时间写入；保存/交卷前 `markAttemptExpiredIfNeeded` 结算。
5. **软删除**：讨论/回复使用 `withdrawn`，不物理删除。
6. **索引**：列表查询按 `(course_id, status, published_at)`、`(student_id, updated_at)` 等建立普通索引。

## 4. 测试库

`server-java/src/test/resources/schema-h2.sql` 与 V002 保持同构（H2 MySQL 模式），
供 63 项后端集成测试使用；`ApiTestBase.resetDatabase` 按外键依赖顺序清理业务表。
