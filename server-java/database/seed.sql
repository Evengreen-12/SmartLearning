-- =====================================================================
-- 知行课堂 SmartLearning — 本地开发演示数据
--
-- 仅用于本地开发 / 课程演示环境，禁止导入正式运行环境。
-- 演示账号密码为公开的演示口令，数据库中只保存 Argon2id 哈希：
--   学生：demo_student / Student123456
--   教师：demo_teacher / Teacher123456
--
-- 重复执行安全：使用 INSERT ... SELECT ... WHERE NOT EXISTS。
-- =====================================================================

INSERT INTO users (username, display_name, email, password_hash, role,
                   email_verified_at, avatar_url, is_active, created_at, updated_at)
SELECT 'demo_student', '演示学生', 'demo.student@example.com',
       '$argon2id$v=19$m=65536,t=3,p=4$l/cbMmCDk0atWRsCEXNrIA$P36Z1WvL6hPI97xzt22nXp9IYnvbD0rlgNoTcvN6PSo',
       'student', UTC_TIMESTAMP(), NULL, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'demo_student');

INSERT INTO users (username, display_name, email, password_hash, role,
                   email_verified_at, avatar_url, is_active, created_at, updated_at)
SELECT 'demo_teacher', '演示教师', 'demo.teacher@example.com',
       '$argon2id$v=19$m=65536,t=3,p=4$pw3vCUGv1zIOZGygGl3CcA$tV9SQRN9Tl6h7wt31xTrrimNfrUSPesWDZ3NgMhNYOU',
       'teacher', UTC_TIMESTAMP(), NULL, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'demo_teacher');

-- =====================================================================
-- 学生端业务演示数据（课程 / 章节 / 课时 / 资料 / 考试 / 讨论 / 公告 / 直播）
-- 全部使用 INSERT ... SELECT ... WHERE NOT EXISTS，可重复执行。
-- =====================================================================

INSERT INTO course_categories (name, sort_order, created_at, updated_at)
SELECT '编程开发', 10, UTC_TIMESTAMP(), UTC_TIMESTAMP() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM course_categories WHERE name = '编程开发');
INSERT INTO course_categories (name, sort_order, created_at, updated_at)
SELECT '数学', 20, UTC_TIMESTAMP(), UTC_TIMESTAMP() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM course_categories WHERE name = '数学');
INSERT INTO course_categories (name, sort_order, created_at, updated_at)
SELECT '英语', 30, UTC_TIMESTAMP(), UTC_TIMESTAMP() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM course_categories WHERE name = '英语');
INSERT INTO course_categories (name, sort_order, created_at, updated_at)
SELECT '设计', 40, UTC_TIMESTAMP(), UTC_TIMESTAMP() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM course_categories WHERE name = '设计');
INSERT INTO course_categories (name, sort_order, created_at, updated_at)
SELECT '考研', 50, UTC_TIMESTAMP(), UTC_TIMESTAMP() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM course_categories WHERE name = '考研');

INSERT INTO courses (category_id, teacher_id, title, summary, cover_url, objectives,
                     target_audience, difficulty, status, popularity, published_at,
                     created_at, updated_at)
SELECT (SELECT id FROM course_categories WHERE name = '编程开发'),
       (SELECT id FROM users WHERE username = 'demo_teacher'),
       'Kotlin 从入门到实战',
       '系统掌握 Kotlin 语法与协程，完成可上线的安卓应用。',
       NULL,
       '理解 Kotlin 类型系统与空安全|掌握协程与 Flow 的异步编程|独立完成一个 Android 小应用',
       '零基础或有一门编程语言基础的学生', '入门到进阶', 'published', 98,
       UTC_TIMESTAMP(), UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM courses c JOIN users u ON c.teacher_id = u.id
    WHERE u.username = 'demo_teacher' AND c.title = 'Kotlin 从入门到实战');

INSERT INTO courses (category_id, teacher_id, title, summary, cover_url, objectives,
                     target_audience, difficulty, status, popularity, published_at,
                     created_at, updated_at)
SELECT (SELECT id FROM course_categories WHERE name = '编程开发'),
       (SELECT id FROM users WHERE username = 'demo_teacher'),
       'Jetpack Compose 实战',
       '用声明式 UI 构建现代化 Android 界面。',
       NULL,
       '掌握 Compose 状态管理|理解布局与主题体系|完成可交互的界面开发',
       '已具备 Kotlin 基础的开发者', '进阶', 'published', 95,
       UTC_TIMESTAMP(), UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM courses c JOIN users u ON c.teacher_id = u.id
    WHERE u.username = 'demo_teacher' AND c.title = 'Jetpack Compose 实战');

INSERT INTO courses (category_id, teacher_id, title, summary, cover_url, objectives,
                     target_audience, difficulty, status, popularity, published_at,
                     created_at, updated_at)
SELECT (SELECT id FROM course_categories WHERE name = '数学'),
       (SELECT id FROM users WHERE username = 'demo_teacher'),
       '高等数学（上）',
       '以极限与微分为主线，夯实大学数学基础。',
       NULL,
       '理解极限与连续性|掌握导数与微分计算|能够解决基础应用题',
       '理工科本科生', '基础', 'published', 88,
       UTC_TIMESTAMP(), UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM courses c JOIN users u ON c.teacher_id = u.id
    WHERE u.username = 'demo_teacher' AND c.title = '高等数学（上）');

INSERT INTO courses (category_id, teacher_id, title, summary, cover_url, objectives,
                     target_audience, difficulty, status, popularity, published_at,
                     created_at, updated_at)
SELECT (SELECT id FROM course_categories WHERE name = '英语'),
       (SELECT id FROM users WHERE username = 'demo_teacher'),
       '大学英语四级冲刺',
       '高频词汇、听力与写作技巧一站式突破。',
       NULL,
       '掌握四级核心词汇|提升听力与阅读速度|熟悉写作与翻译模板',
       '准备参加四级考试的学生', '强化', 'published', 90,
       UTC_TIMESTAMP(), UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM courses c JOIN users u ON c.teacher_id = u.id
    WHERE u.username = 'demo_teacher' AND c.title = '大学英语四级冲刺');

-- 章节（课程按标题定位）
INSERT INTO course_chapters (course_id, title, sort_order, created_at, updated_at)
SELECT c.id, '第一章 课程导学', 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c JOIN users u ON c.teacher_id = u.id
WHERE u.username = 'demo_teacher' AND c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM course_chapters ch WHERE ch.course_id = c.id AND ch.sort_order = 1);

INSERT INTO course_chapters (course_id, title, sort_order, created_at, updated_at)
SELECT c.id, '第二章 核心知识', 2, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c JOIN users u ON c.teacher_id = u.id
WHERE u.username = 'demo_teacher' AND c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM course_chapters ch WHERE ch.course_id = c.id AND ch.sort_order = 2);

INSERT INTO course_chapters (course_id, title, sort_order, created_at, updated_at)
SELECT c.id, '第一章 数学基础', 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c JOIN users u ON c.teacher_id = u.id
WHERE u.username = 'demo_teacher' AND c.title = '高等数学（上）'
  AND NOT EXISTS (SELECT 1 FROM course_chapters ch WHERE ch.course_id = c.id AND ch.sort_order = 1);

INSERT INTO course_chapters (course_id, title, sort_order, created_at, updated_at)
SELECT c.id, '第一章 词汇与听力', 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c JOIN users u ON c.teacher_id = u.id
WHERE u.username = 'demo_teacher' AND c.title = '大学英语四级冲刺'
  AND NOT EXISTS (SELECT 1 FROM course_chapters ch WHERE ch.course_id = c.id AND ch.sort_order = 1);

INSERT INTO course_chapters (course_id, title, sort_order, created_at, updated_at)
SELECT c.id, '第一章 Compose 入门', 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c JOIN users u ON c.teacher_id = u.id
WHERE u.username = 'demo_teacher' AND c.title = 'Jetpack Compose 实战'
  AND NOT EXISTS (SELECT 1 FROM course_chapters ch WHERE ch.course_id = c.id AND ch.sort_order = 1);

-- 课时（公开样例视频，真实可播放；接入真实课程时由教师上传/填写 video_url）
INSERT INTO course_lessons (chapter_id, course_id, title, video_url, duration_seconds,
                            description, sort_order, is_preview, created_at, updated_at)
SELECT ch.id, ch.course_id, '1.1 课程介绍与学习路线',
       'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4',
       596, '本节课介绍课程目标、学习路线与考核方式。', 1, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM course_chapters ch JOIN courses c ON ch.course_id = c.id
WHERE c.title = 'Kotlin 从入门到实战' AND ch.sort_order = 1
  AND NOT EXISTS (SELECT 1 FROM course_lessons l WHERE l.chapter_id = ch.id AND l.sort_order = 1);

INSERT INTO course_lessons (chapter_id, course_id, title, video_url, duration_seconds,
                            description, sort_order, is_preview, created_at, updated_at)
SELECT ch.id, ch.course_id, '1.2 环境准备',
       'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4',
       653, '搭建 Kotlin 开发环境并运行第一个程序。', 2, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM course_chapters ch JOIN courses c ON ch.course_id = c.id
WHERE c.title = 'Kotlin 从入门到实战' AND ch.sort_order = 1
  AND NOT EXISTS (SELECT 1 FROM course_lessons l WHERE l.chapter_id = ch.id AND l.sort_order = 2);

INSERT INTO course_lessons (chapter_id, course_id, title, video_url, duration_seconds,
                            description, sort_order, is_preview, created_at, updated_at)
SELECT ch.id, ch.course_id, '2.1 协程基础',
       'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4',
       60, '理解挂起函数、作用域与结构化并发。', 1, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM course_chapters ch JOIN courses c ON ch.course_id = c.id
WHERE c.title = 'Kotlin 从入门到实战' AND ch.sort_order = 2
  AND NOT EXISTS (SELECT 1 FROM course_lessons l WHERE l.chapter_id = ch.id AND l.sort_order = 1);

INSERT INTO course_lessons (chapter_id, course_id, title, video_url, duration_seconds,
                            description, sort_order, is_preview, created_at, updated_at)
SELECT ch.id, ch.course_id, '1.1 极限的定义',
       'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4',
       60, '从数列极限引入函数极限的严格定义。', 1, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM course_chapters ch JOIN courses c ON ch.course_id = c.id
WHERE c.title = '高等数学（上）' AND ch.sort_order = 1
  AND NOT EXISTS (SELECT 1 FROM course_lessons l WHERE l.chapter_id = ch.id AND l.sort_order = 1);

INSERT INTO course_lessons (chapter_id, course_id, title, video_url, duration_seconds,
                            description, sort_order, is_preview, created_at, updated_at)
SELECT ch.id, ch.course_id, '1.2 重要极限',
       'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4',
       60, '掌握两个重要极限及常见变形。', 2, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM course_chapters ch JOIN courses c ON ch.course_id = c.id
WHERE c.title = '高等数学（上）' AND ch.sort_order = 1
  AND NOT EXISTS (SELECT 1 FROM course_lessons l WHERE l.chapter_id = ch.id AND l.sort_order = 2);

INSERT INTO course_lessons (chapter_id, course_id, title, video_url, duration_seconds,
                            description, sort_order, is_preview, created_at, updated_at)
SELECT ch.id, ch.course_id, '1.1 高频词汇精讲',
       'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4',
       60, '按主题记忆四级高频词汇。', 1, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM course_chapters ch JOIN courses c ON ch.course_id = c.id
WHERE c.title = '大学英语四级冲刺' AND ch.sort_order = 1
  AND NOT EXISTS (SELECT 1 FROM course_lessons l WHERE l.chapter_id = ch.id AND l.sort_order = 1);

INSERT INTO course_lessons (chapter_id, course_id, title, video_url, duration_seconds,
                            description, sort_order, is_preview, created_at, updated_at)
SELECT ch.id, ch.course_id, '1.1 Compose 基础概念',
       'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerMeltdowns.mp4',
       60, '理解可组合函数与重组机制。', 1, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM course_chapters ch JOIN courses c ON ch.course_id = c.id
WHERE c.title = 'Jetpack Compose 实战' AND ch.sort_order = 1
  AND NOT EXISTS (SELECT 1 FROM course_lessons l WHERE l.chapter_id = ch.id AND l.sort_order = 1);

-- 学习资料
INSERT INTO course_resources (course_id, lesson_id, title, file_url, file_type, size_bytes,
                              required, withdrawn, created_at, updated_at)
SELECT c.id, (SELECT l.id FROM course_lessons l WHERE l.course_id = c.id AND l.sort_order = 1
              ORDER BY l.id LIMIT 1),
       '课程讲义.pdf',
       'https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf',
       'pdf', 13264, 1, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c WHERE c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM course_resources r
                  WHERE r.course_id = c.id AND r.title = '课程讲义.pdf');

INSERT INTO course_resources (course_id, lesson_id, title, file_url, file_type, size_bytes,
                              required, withdrawn, created_at, updated_at)
SELECT c.id, NULL, '极限公式速查表.txt',
       'https://www.w3.org/TR/PNG/iso_8859-1.txt',
       'txt', 12288, 0, 0, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c WHERE c.title = '高等数学（上）'
  AND NOT EXISTS (SELECT 1 FROM course_resources r
                  WHERE r.course_id = c.id AND r.title = '极限公式速查表.txt');

-- 题库：五种题型各一题（Kotlin 课程）
INSERT INTO questions (course_id, teacher_id, question_type, stem, analysis,
                       knowledge_tag, score, created_at, updated_at)
SELECT c.id, c.teacher_id, 'single', '在 Kotlin 中，用于声明挂起函数的关键字是？',
       'suspend 用于标记挂起函数，只能在协程或另一个挂起函数中调用。',
       '协程', 20, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c WHERE c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM questions q WHERE q.course_id = c.id
                  AND q.stem = '在 Kotlin 中，用于声明挂起函数的关键字是？');

INSERT INTO questions (course_id, teacher_id, question_type, stem, analysis,
                       knowledge_tag, score, created_at, updated_at)
SELECT c.id, c.teacher_id, 'multiple', '以下哪些属于 Kotlin 空安全相关特性？（多选）',
       '可空类型 String? 与安全调用 ?. 都属于空安全体系；!! 是强制非空，属于不安全操作。',
       '空安全', 20, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c WHERE c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM questions q WHERE q.course_id = c.id
                  AND q.stem = '以下哪些属于 Kotlin 空安全相关特性？（多选）');

INSERT INTO questions (course_id, teacher_id, question_type, stem, analysis,
                       knowledge_tag, score, created_at, updated_at)
SELECT c.id, c.teacher_id, 'judge', 'suspend 函数可以直接在普通函数中调用。',
       '错误。suspend 函数只能在协程或其他挂起函数中调用。',
       '协程', 20, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c WHERE c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM questions q WHERE q.course_id = c.id
                  AND q.stem = 'suspend 函数可以直接在普通函数中调用。');

INSERT INTO questions (course_id, teacher_id, question_type, stem, analysis,
                       knowledge_tag, score, created_at, updated_at)
SELECT c.id, c.teacher_id, 'blank', 'Kotlin 中使用 ____ 关键字定义只读变量。',
       'val 定义只读变量，var 定义可变变量。',
       '基础语法', 20, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c WHERE c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM questions q WHERE q.course_id = c.id
                  AND q.stem = 'Kotlin 中使用 ____ 关键字定义只读变量。');

INSERT INTO questions (course_id, teacher_id, question_type, stem, analysis,
                       knowledge_tag, score, created_at, updated_at)
SELECT c.id, c.teacher_id, 'short', '简述结构化并发解决了什么问题。',
       '结构化并发保证协程的生命周期与作用域绑定，父协程等待子协程完成，异常可集中处理，避免协程泄漏。',
       '协程', 20, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c WHERE c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM questions q WHERE q.course_id = c.id
                  AND q.stem = '简述结构化并发解决了什么问题。');

-- 单选项
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'A', 'suspend', 1, 1 FROM questions q
WHERE q.stem = '在 Kotlin 中，用于声明挂起函数的关键字是？'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'A');
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'B', 'async', 0, 2 FROM questions q
WHERE q.stem = '在 Kotlin 中，用于声明挂起函数的关键字是？'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'B');
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'C', 'await', 0, 3 FROM questions q
WHERE q.stem = '在 Kotlin 中，用于声明挂起函数的关键字是？'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'C');
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'D', 'yield', 0, 4 FROM questions q
WHERE q.stem = '在 Kotlin 中，用于声明挂起函数的关键字是？'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'D');

-- 多选项
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'A', '可空类型 String?', 1, 1 FROM questions q
WHERE q.stem = '以下哪些属于 Kotlin 空安全相关特性？（多选）'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'A');
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'B', '安全调用 ?.', 1, 2 FROM questions q
WHERE q.stem = '以下哪些属于 Kotlin 空安全相关特性？（多选）'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'B');
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'C', 'Elvis 运算符 ?:', 1, 3 FROM questions q
WHERE q.stem = '以下哪些属于 Kotlin 空安全相关特性？（多选）'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'C');
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'D', '强制非空 !!', 0, 4 FROM questions q
WHERE q.stem = '以下哪些属于 Kotlin 空安全相关特性？（多选）'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'D');

-- 判断题选项
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'A', '正确', 0, 1 FROM questions q
WHERE q.stem = 'suspend 函数可以直接在普通函数中调用。'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'A');
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'B', '错误', 1, 2 FROM questions q
WHERE q.stem = 'suspend 函数可以直接在普通函数中调用。'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'B');

-- 填空 / 简答参考答案（仅用于服务端评分与结果页展示，获取试题接口不会返回）
INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'ANSWER', 'val', 1, 1 FROM questions q
WHERE q.stem = 'Kotlin 中使用 ____ 关键字定义只读变量。'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'ANSWER');

INSERT INTO question_options (question_id, option_key, content, is_correct, sort_order)
SELECT q.id, 'REFERENCE',
       '结构化并发保证协程生命周期与作用域绑定，父协程等待子协程完成，异常可集中处理，避免协程泄漏。',
       1, 1 FROM questions q
WHERE q.stem = '简述结构化并发解决了什么问题。'
  AND NOT EXISTS (SELECT 1 FROM question_options o WHERE o.question_id = q.id AND o.option_key = 'REFERENCE');


-- 练习卷（结果已发布，便于学生查看逐题解析）
INSERT INTO exams (course_id, teacher_id, title, description, exam_type, duration_minutes,
                   total_score, pass_score, max_attempts, status, result_released,
                   start_at, end_at, created_at, updated_at)
SELECT c.id, c.teacher_id, 'Kotlin 章节练习', '覆盖协程、空安全与基础语法的可重复练习。',
       'practice', 30, 100, 60, 20, 'published', 1, NULL, NULL,
       UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c WHERE c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM exams e WHERE e.course_id = c.id AND e.title = 'Kotlin 章节练习');

INSERT INTO exam_questions (exam_id, question_id, sort_order, score)
SELECT e.id, q.id, ROW_NUMBER() OVER (ORDER BY q.id), q.score
FROM exams e JOIN questions q ON q.course_id = e.course_id
WHERE e.title = 'Kotlin 章节练习'
  AND NOT EXISTS (SELECT 1 FROM exam_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);

-- 正式考试（结果未发布，用于验证成绩发布权限与待批阅状态）
INSERT INTO exams (course_id, teacher_id, title, description, exam_type, duration_minutes,
                   total_score, pass_score, max_attempts, status, result_released,
                   start_at, end_at, created_at, updated_at)
SELECT c.id, c.teacher_id, 'Kotlin 阶段正式考试', '限时 30 分钟，正式考试结果由教师发布。',
       'formal', 30, 100, 60, 1, 'published', 0, NULL, NULL,
       UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c WHERE c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM exams e WHERE e.course_id = c.id AND e.title = 'Kotlin 阶段正式考试');

INSERT INTO exam_questions (exam_id, question_id, sort_order, score)
SELECT e.id, q.id, ROW_NUMBER() OVER (ORDER BY q.id), q.score
FROM exams e JOIN questions q ON q.course_id = e.course_id
WHERE e.title = 'Kotlin 阶段正式考试'
  AND NOT EXISTS (SELECT 1 FROM exam_questions eq WHERE eq.exam_id = e.id AND eq.question_id = q.id);

-- 公告
INSERT INTO announcements (course_id, author_id, title, content, published_at, created_at)
SELECT NULL, (SELECT id FROM users WHERE username = 'demo_teacher'),
       '关于期中考试安排的通知',
       '各位同学：本学期期中考试将于第 12 周进行，具体考试科目与时间安排请查看各课程公告。请提前做好复习准备。',
       UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM announcements WHERE title = '关于期中考试安排的通知');

INSERT INTO announcements (course_id, author_id, title, content, published_at, created_at)
SELECT (SELECT id FROM courses WHERE title = 'Kotlin 从入门到实战' LIMIT 1),
       (SELECT id FROM users WHERE username = 'demo_teacher'),
       'Kotlin 课程直播答疑安排',
       '本周五 20:00 将进行课程直播答疑，请提前在讨论区提交问题。',
       UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM announcements WHERE title = 'Kotlin 课程直播答疑安排');

-- 直播（stream_url 指向本地 MediaMTX 默认 HLS 地址，需实际启动 MediaMTX 后才可播放）
INSERT INTO live_sessions (course_id, teacher_id, title, description, stream_url, status,
                           scheduled_start, started_at, ended_at, created_at, updated_at)
SELECT c.id, c.teacher_id, 'Kotlin 协程实战直播', '结合示例讲解协程调度与异常处理。',
       NULL, 'scheduled', DATE_ADD(UTC_TIMESTAMP(), INTERVAL 1 DAY), NULL, NULL,
       UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM courses c WHERE c.title = 'Kotlin 从入门到实战'
  AND NOT EXISTS (SELECT 1 FROM live_sessions l WHERE l.title = 'Kotlin 协程实战直播');
