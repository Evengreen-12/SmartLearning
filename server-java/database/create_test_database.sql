-- =====================================================================
-- 知行课堂 SmartLearning — 独立测试数据库（需 MySQL root 执行一次）
--
-- 用途：
--   * 自动化测试与并发验证必须使用独立数据库，禁止污染 smartlearning；
--   * 当前应用账号 smartlearning_app 只有 smartlearning 库的读写权限，
--     无法自行创建测试库，因此需要管理员执行本脚本。
--
-- 执行方式（root）：
--   mysql -h 127.0.0.1 -P 3306 -u root -p < database/create_test_database.sql
-- =====================================================================

CREATE DATABASE IF NOT EXISTS smartlearning_test
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

GRANT SELECT, INSERT, UPDATE, DELETE
    ON smartlearning_test.* TO 'smartlearning_app'@'127.0.0.1';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, DROP, REFERENCES, INDEX, ALTER
    ON smartlearning_test.* TO 'smartlearning_migrator'@'127.0.0.1';

FLUSH PRIVILEGES;
