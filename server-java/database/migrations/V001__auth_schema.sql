-- =====================================================================
-- 知行课堂 SmartLearning — Java 版数据库迁移 V001（认证模块）
-- 目标数据库：MySQL 8.4
--
-- 说明：
-- 1. 只使用 CREATE TABLE IF NOT EXISTS / INSERT IGNORE，可重复执行；
-- 2. 不执行 DROP DATABASE、不清空已有数据、不影响其他数据库；
-- 3. 表结构与原 FastAPI + Alembic 创建的 smartlearning 库完全一致。
-- 执行账号：建议使用 smartlearning_migrator（具备 DDL 权限）。
-- =====================================================================

CREATE TABLE IF NOT EXISTS schema_migrations (
    version VARCHAR(32) NOT NULL,
    description VARCHAR(255) NOT NULL,
    applied_at DATETIME NOT NULL,
    PRIMARY KEY (version)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(32) NOT NULL,
    display_name VARCHAR(64) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(16) NOT NULL,
    email_verified_at DATETIME DEFAULT NULL,
    avatar_url VARCHAR(512) DEFAULT NULL,
    is_active TINYINT(1) NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_users_username (username),
    UNIQUE KEY uq_users_email (email),
    KEY ix_users_username (username),
    KEY ix_users_email (email),
    CONSTRAINT ck_users_role CHECK (role IN ('student', 'teacher'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS email_verification_codes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL,
    code_hash VARCHAR(128) NOT NULL,
    purpose VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL,
    expires_at DATETIME NOT NULL,
    consumed_at DATETIME DEFAULT NULL,
    failed_attempts INT NOT NULL,
    ip_address VARCHAR(64) DEFAULT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_email_verification_codes_email (email),
    KEY ix_email_codes_email_purpose (email, purpose),
    KEY ix_email_codes_ip (ip_address),
    CONSTRAINT ck_email_codes_purpose CHECK (purpose IN ('register', 'login', 'reset_password')),
    CONSTRAINT ck_email_codes_status CHECK (status IN ('pending', 'sent', 'skipped', 'failed'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS auth_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    family_id VARCHAR(36) NOT NULL,
    refresh_token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME NOT NULL,
    revoked_at DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_auth_sessions_refresh_token_hash (refresh_token_hash),
    KEY ix_auth_sessions_user_id (user_id),
    KEY ix_auth_sessions_family_id (family_id),
    CONSTRAINT auth_sessions_ibfk_1 FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT IGNORE INTO schema_migrations (version, description, applied_at)
VALUES ('V001', 'auth schema: users / email_verification_codes / auth_sessions', UTC_TIMESTAMP());
