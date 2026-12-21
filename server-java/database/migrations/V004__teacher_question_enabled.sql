-- =====================================================================
-- 知行课堂 SmartLearning — 数据库迁移 V004（教师端题库启用状态）
-- 目标数据库：MySQL 8.4
--
-- 说明：
-- 1. 教师端题库需要「启用 / 停用」状态，questions 表原先没有该列；
-- 2. 使用 information_schema 条件判断，可重复执行，不改动已有数据；
-- 3. 默认值 1，历史题目全部视为启用，学生端考试行为不变。
-- =====================================================================

SET @db := DATABASE();

SET @sql := (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE questions ADD COLUMN enabled TINYINT(1) NOT NULL DEFAULT 1 AFTER score',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'questions' AND COLUMN_NAME = 'enabled');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

INSERT IGNORE INTO schema_migrations (version, description, applied_at)
VALUES ('V004', 'teacher question bank: questions.enabled', UTC_TIMESTAMP());
