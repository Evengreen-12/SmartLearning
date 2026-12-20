-- =====================================================================
-- 知行课堂 SmartLearning — 数据库迁移 V003（课程电商化 / 社区笔记 / 推荐 / AI / 视频托管）
-- 目标数据库：MySQL 8.4
--
-- 说明：
-- 1. V002 建表时遗漏了 4073807 提交新增业务所需的列与表，这里补齐；
-- 2. 使用 CREATE TABLE IF NOT EXISTS 与 information_schema 条件判断，可重复执行；
-- 3. 不修改、不删除已有业务数据。
-- 执行账号：建议使用 smartlearning_migrator（具备 DDL 权限）。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 课程表补齐电商化字段
-- ---------------------------------------------------------------------
SET @db := DATABASE();

SET @sql := (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE courses ADD COLUMN course_type VARCHAR(16) NOT NULL DEFAULT ''free'' AFTER cover_url',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'courses' AND COLUMN_NAME = 'course_type');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE courses ADD COLUMN price DECIMAL(10,2) NOT NULL DEFAULT 0 AFTER course_type',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'courses' AND COLUMN_NAME = 'price');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE courses ADD COLUMN cover_img VARCHAR(512) DEFAULT NULL AFTER price',
    'DO 0')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'courses' AND COLUMN_NAME = 'cover_img');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------
-- 考试风控记录：切后台 / 多窗口 / 分屏等事件，仅留存供教师查看
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS exam_risk_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    attempt_id BIGINT NOT NULL,
    exam_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    occurred_at DATETIME NOT NULL,
    detail VARCHAR(255) DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY ix_exam_risk_attempt (attempt_id),
    KEY ix_exam_risk_exam (exam_id),
    CONSTRAINT fk_exam_risk_attempt FOREIGN KEY (attempt_id)
        REFERENCES exam_attempts (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 视频资源托管
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS videos (
    id BIGINT NOT NULL AUTO_INCREMENT,
    lesson_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    storage_path VARCHAR(512) NOT NULL,
    file_size BIGINT NOT NULL DEFAULT 0,
    duration_seconds INT DEFAULT NULL,
    md5_hash CHAR(32) DEFAULT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ok',
    uploaded_by BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY ix_videos_lesson (lesson_id),
    KEY ix_videos_course (course_id),
    CONSTRAINT fk_videos_lesson FOREIGN KEY (lesson_id)
        REFERENCES course_lessons (id) ON DELETE CASCADE,
    CONSTRAINT fk_videos_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 用户行为日志（协同过滤数据源）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_behavior_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    behavior_type VARCHAR(32) NOT NULL,
    weight DOUBLE NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY ix_behavior_user (user_id),
    KEY ix_behavior_course (course_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 推荐预计算结果
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS course_recommendations (
    user_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    score DOUBLE NOT NULL DEFAULT 0,
    source VARCHAR(16) NOT NULL DEFAULT 'cf',
    reason VARCHAR(64) DEFAULT NULL,
    computed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, course_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 视频字幕分片（视频上传后生成，带时间戳）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS video_subtitle_segments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    video_id BIGINT NOT NULL,
    segment_index INT NOT NULL DEFAULT 0,
    start_second INT NOT NULL,
    end_second INT NOT NULL,
    content TEXT DEFAULT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_segments_video_idx (video_id, segment_index)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- AI 知识点 / 总结缓存
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ai_knowledge_cache (
    id BIGINT NOT NULL AUTO_INCREMENT,
    cache_key VARCHAR(160) NOT NULL,
    kind VARCHAR(32) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_ai_cache_key (cache_key)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 课程电商化 / 社区笔记
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS course_subscribe (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    subscribe_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_subscribe (student_id, course_id),
    KEY ix_subscribe_course (course_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS course_order (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_no VARCHAR(64) NOT NULL,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    order_status VARCHAR(16) NOT NULL DEFAULT 'pending',
    order_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_time DATETIME DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_order_no (order_no),
    KEY ix_order_student (student_id),
    KEY ix_order_course (course_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS course_review (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    star_score INT NOT NULL,
    content TEXT DEFAULT NULL,
    img_url VARCHAR(512) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY ix_review_course (course_id),
    KEY ix_review_student (student_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS study_note (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    course_id BIGINT DEFAULT NULL,
    content TEXT NOT NULL,
    img_url VARCHAR(512) DEFAULT NULL,
    like_count INT NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY ix_study_note_student (student_id),
    KEY ix_study_note_course (course_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS note_like (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    note_id BIGINT NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_note_like (student_id, note_id),
    KEY ix_note_like_note (note_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS note_comment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    note_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    img_url VARCHAR(512) DEFAULT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY ix_note_comment_note (note_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

INSERT IGNORE INTO schema_migrations (version, description, applied_at)
VALUES ('V003', 'commerce / community notes / recommendations / ai / video hosting',
        UTC_TIMESTAMP());
