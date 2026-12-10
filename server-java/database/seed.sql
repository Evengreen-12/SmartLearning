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
