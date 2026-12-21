# 验收数据清单与安全清理预案（本轮不执行）

> 说明：按用户要求，**本轮禁止执行任何真实业务数据删除**。本文件只做"清单 + 可执行但未执行的 SQL"。
> SQL 默认以 `START TRANSACTION` 开始、以 `ROLLBACK` 结束，人工确认后再改成 `COMMIT`。

## 1. 环境与连接方式

```powershell
$mysql = "D:\Software\mysql-8.4.8-winx64\mysql-8.4.8-winx64\bin\mysql.exe"
& $mysql "--host=127.0.0.1" "--user=smartlearning_app" "--password=12345" `
        "--database=smartlearning" "--default-character-set=utf8mb4" "--execute=<SQL>"
```

## 2. 验收数据清单（2026-12-21 快照）

### 2.1 课程域

| 对象 | ID | 标识 |
| --- | --- | --- |
| 课程 | `10` | `Android移动应用开发验收课程` |
| 课程 | `12` | `Android移动应用开发验收课程 - 175036` |
| 章节 | `11`、`12` | 两门课的「第一章 环境与工程结构」 |
| 课时 | `15`、`16`（课程 10）；`17`、`18`（课程 12） | 1.1 开发环境搭建 / 1.2 第一个 Compose 页面 |
| 报名 | `course_enrollments` 中 `student_id=2` 对应课程 10、12 的记录 | 学生已订阅 |
| 学习进度 | `learning_progress` 5 行（含课时 15/17 的观看秒数） | 支撑"继续学习 01:35" |

### 2.2 考试域

| 对象 | ID | 标识 |
| --- | --- | --- |
| 考试 | `13`–`17` | `【验收】五题型全链路考试 - 180845/180932/181046/181157/181210`（课程 12，满分 40） |
| 历史自动验收考试 | `7`、`10`、`11`、`12` | `自动验收考试(2)`（课程 8） |
| 答卷 | `12`–`15` | attempt 12→exam 14（15 分）、13→exam 15（15 分）、14→exam 16（38 分）、15→exam 17（38 分） |
| 作答明细 | `exam_answers` 共 44 行 | 与上述 attempt 关联 |
| 题库 | `questions` / `question_options`（课程 12、8 的验收题） | 五题型样例 |

### 2.3 直播域

| 对象 | 标识 |
| --- | --- |
| 直播间 | `room_5e216c490357471a`（验收直播课 - 180243，直播中）、`room_63c49a49358e414e`（验收直播课 - 180307，已结束） |
| 聊天消息 | `live_message` 3 条（"老师你好，能听到吗？"×2、"LiveTestFromUI"） |

### 2.4 其他

| 表 | 行数 | 说明 |
| --- | --- | --- |
| `discussions` | 1 | 课程讨论验收帖 |
| `learning_progress` | 5 | 视频观看进度 |
| `course_enrollments` | 5 | 订阅关系 |
| `exams` / `exam_attempts` / `exam_answers` | 12 / 13 / 44 | 考试全链路证据 |

### 2.5 截图证据（`D:\AndroidProjects\_shots\`）

| 编号 | 内容 |
| --- | --- |
| 86–101 | 直播列表/观看、成绩中心、成绩报告、逐题解析、考试列表、五题型作答、答案卡、交卷确认 |
| 102–104 | 直播列表、直播观看、直播聊天发送成功 |
| 110、114 | 教师端考试管理、批阅弹窗 |
| 120 | 清理后首次启动（教师工作台） |
| 121 | 教师课程编辑弹窗（分类/难度来自真实数据） |
| 122、123、124 | 学生登录过程 |
| 125 | 直播观看页（真实聊天记录） |
| 126 | 学生"我的"页 |

## 3. 外键依赖关系（删除顺序依据）

```
users
 ├─ courses(teacher_id) ─┬─ course_chapters ─ course_lessons ─┬─ videos
 │                       │                                   ├─ course_resources ─ resource_completion
 │                       │                                   ├─ learning_progress / learning_sessions / learning_watch_segments
 │                       │                                   ├─ notes
 │                       │                                   └─ ai_conversations ─ ai_messages
 │                       ├─ course_enrollments / favorites / announcements
 │                       ├─ discussions ─ discussion_replies / discussion_likes
 │                       ├─ live_sessions（课程直播排期）
 │                       ├─ questions ─ question_options
 │                       └─ exams ─┬─ exam_questions（→ questions）
 │                                └─ exam_attempts ─┬─ exam_answers（→ questions）
 │                                                  └─ exam_risk_record
 └─ live_room（server-live 写入，无 FK）─ live_message（按 room_id 关联，无 FK）
```

要点：**子表先删、父表后删**；`live_room` / `live_message` 之间没有数据库外键，只能按 `room_id` 字符串匹配。

## 4. 安全清理 SQL（预案，未执行）

```sql
-- ============ 0. 预检：确认待删范围（只读） ============
SELECT COUNT(*) AS courses_10_12   FROM courses WHERE id IN (10,12);
SELECT COUNT(*) AS exams_13_17     FROM exams   WHERE id BETWEEN 13 AND 17;
SELECT COUNT(*) AS attempts_12_15  FROM exam_attempts WHERE id BETWEEN 12 AND 15;
SELECT COUNT(*) AS msgs_two_rooms  FROM live_message
 WHERE room_id IN ('room_5e216c490357471a','room_63c49a49358e414e');
-- 必须为 0：确认没有其他学生/考试复用这些对象
SELECT COUNT(*) AS other_attempts FROM exam_attempts
 WHERE exam_id BETWEEN 13 AND 17 AND id NOT BETWEEN 12 AND 15;
SELECT COUNT(*) AS other_msgs FROM live_message
 WHERE room_id IN ('room_5e216c490357471a','room_63c49a49358e414e')
   AND user_name <> '演示学生';

START TRANSACTION;

-- ============ 1. 考试域（子 → 父） ============
DELETE FROM exam_answers     WHERE attempt_id BETWEEN 12 AND 15;
DELETE FROM exam_risk_record WHERE attempt_id BETWEEN 12 AND 15;
DELETE FROM exam_attempts    WHERE id BETWEEN 12 AND 15;             -- 仅 attempt 12–15
DELETE FROM exam_questions   WHERE exam_id BETWEEN 13 AND 17;        -- 仅【验收】考试
DELETE FROM exams            WHERE id BETWEEN 13 AND 17
                             AND title LIKE '【验收】%';             -- 双条件防误删

-- 课程 12 的验收题库：仅删除"既不属于任何现存考试、也没有被任何答卷引用"的题
DELETE q FROM questions q
 WHERE q.course_id = 12
   AND NOT EXISTS (SELECT 1 FROM exam_questions eq WHERE eq.question_id = q.id)
   AND NOT EXISTS (SELECT 1 FROM exam_answers   ea WHERE ea.question_id = q.id);
DELETE qo FROM question_options qo
 WHERE NOT EXISTS (SELECT 1 FROM questions q WHERE q.id = qo.question_id);

-- ============ 2. 直播域（无 FK，按 room_id） ============
DELETE FROM live_message
 WHERE room_id IN ('room_5e216c490357471a','room_63c49a49358e414e');
DELETE FROM live_sessions WHERE course_id IN (10,12);
DELETE FROM live_room
 WHERE room_id IN ('room_5e216c490357471a','room_63c49a49358e414e');

-- ============ 3. 课程域（子 → 父） ============
DELETE lw FROM learning_watch_segments lw
  JOIN course_lessons l ON l.id = lw.lesson_id WHERE l.course_id IN (10,12);
DELETE ls FROM learning_sessions ls
  JOIN course_lessons l ON l.id = ls.lesson_id WHERE l.course_id IN (10,12);
DELETE lp FROM learning_progress lp WHERE lp.course_id IN (10,12);
DELETE rc FROM resource_completion rc
  JOIN course_resources r ON r.id = rc.resource_id WHERE r.course_id IN (10,12);
DELETE FROM course_resources WHERE course_id IN (10,12);
DELETE v FROM videos v WHERE v.course_id IN (10,12);
DELETE FROM ai_messages WHERE conversation_id IN
  (SELECT id FROM ai_conversations WHERE course_id IN (10,12));
DELETE FROM ai_conversations WHERE course_id IN (10,12);
DELETE FROM notes      WHERE course_id IN (10,12);
DELETE FROM favorites  WHERE course_id IN (10,12);
DELETE FROM announcements WHERE course_id IN (10,12);
DELETE dl FROM discussion_likes dl
  JOIN discussions d ON d.id = dl.discussion_id WHERE d.course_id IN (10,12);
DELETE dr FROM discussion_replies dr
  JOIN discussions d ON d.id = dr.discussion_id WHERE d.course_id IN (10,12);
DELETE FROM discussions WHERE course_id IN (10,12);
DELETE FROM course_enrollments WHERE course_id IN (10,12);
DELETE FROM course_lessons   WHERE course_id IN (10,12);
DELETE FROM course_chapters  WHERE course_id IN (10,12);
DELETE FROM courses          WHERE id IN (10,12);

-- ============ 4. 校验（删完再看，数量应全部为 0） ============
SELECT (SELECT COUNT(*) FROM courses WHERE id IN (10,12))            AS c_course,
       (SELECT COUNT(*) FROM exams   WHERE id BETWEEN 13 AND 17)     AS c_exam,
       (SELECT COUNT(*) FROM exam_attempts WHERE id BETWEEN 12 AND 15) AS c_attempt,
       (SELECT COUNT(*) FROM live_room
         WHERE room_id IN ('room_5e216c490357471a','room_63c49a49358e414e')) AS c_room;

-- 默认不落库：确认后再把下面这行换成 COMMIT;
ROLLBACK;
```

## 5. 执行前提（人工确认清单）

1. 课程设计报告截图、功能演示录像、正式答辩演示**全部完成**；
2. 已确认除 `demo_student` 外，没有其他学生使用过课程 10/12 或这 5 场考试；
3. 已确认 `live_room` / `live_message` 中除 `演示学生` 外无其他用户发言（预检 SQL 已覆盖）；
4. 已备份：`mysqldump --host=127.0.0.1 --user=smartlearning_app --password=*** smartlearning > smartlearning_backup.sql`；
5. 在**非演示时段**执行，执行前停止 `server-live`（其连接池持有 `live_room` 写入）。

## 6. 本轮实际执行情况

- 删除操作：**0 条**（仅执行了只读 `SELECT` / `DESC` / `SHOW TABLES`）。
- 唯一写入：教师端"课程编辑保存"回归，课程 12 的 `difficulty` 由 `intermediate` 规范为 `中级`，`updated_at` 更新到 2026-12-21 11:16:18 —— 属正常业务写入，非清理动作。
