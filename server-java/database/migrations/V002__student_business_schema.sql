-- =====================================================================
-- 知行课堂 SmartLearning — 数据库迁移 V002（学生端业务模块）
-- 目标数据库：MySQL 8.4
--
-- 说明：
-- 1. 只使用 CREATE TABLE IF NOT EXISTS，可重复执行；
-- 2. 不修改、不删除 V001 已建立的认证表与真实用户数据；
-- 3. 所有时间字段统一存 UTC（与 TimeUtil.utcNow() 一致）；
-- 4. 课程、学习、考试、互动、扩展模块均带主键、外键、唯一约束与索引。
-- 执行账号：建议使用 smartlearning_migrator（具备 DDL 权限）。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 课程模块
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS course_categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_course_categories_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS courses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_id BIGINT DEFAULT NULL,
    teacher_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    summary TEXT NOT NULL,
    cover_url VARCHAR(512) DEFAULT NULL,
    objectives TEXT DEFAULT NULL,
    target_audience VARCHAR(255) DEFAULT NULL,
    difficulty VARCHAR(64) DEFAULT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'draft',
    popularity INT NOT NULL DEFAULT 0,
    published_at DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_courses_teacher_title (teacher_id, title),
    KEY ix_courses_category (category_id),
    KEY ix_courses_status_published (status, published_at),
    CONSTRAINT fk_courses_category FOREIGN KEY (category_id)
        REFERENCES course_categories (id) ON DELETE SET NULL,
    CONSTRAINT fk_courses_teacher FOREIGN KEY (teacher_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_courses_status CHECK (status IN ('draft', 'published', 'archived'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS course_chapters (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_course_chapters_order (course_id, sort_order),
    CONSTRAINT fk_course_chapters_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS course_lessons (
    id BIGINT NOT NULL AUTO_INCREMENT,
    chapter_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    video_url VARCHAR(512) DEFAULT NULL,
    duration_seconds INT NOT NULL DEFAULT 0,
    description TEXT DEFAULT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    is_preview TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_course_lessons_order (chapter_id, sort_order),
    KEY ix_course_lessons_course (course_id),
    CONSTRAINT fk_course_lessons_chapter FOREIGN KEY (chapter_id)
        REFERENCES course_chapters (id) ON DELETE CASCADE,
    CONSTRAINT fk_course_lessons_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS course_resources (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    lesson_id BIGINT DEFAULT NULL,
    title VARCHAR(255) NOT NULL,
    file_url VARCHAR(512) NOT NULL,
    file_type VARCHAR(16) NOT NULL DEFAULT 'pdf',
    size_bytes BIGINT NOT NULL DEFAULT 0,
    required TINYINT(1) NOT NULL DEFAULT 0,
    withdrawn TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_course_resources_course (course_id),
    KEY ix_course_resources_lesson (lesson_id),
    CONSTRAINT fk_course_resources_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_course_resources_lesson FOREIGN KEY (lesson_id)
        REFERENCES course_lessons (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS course_enrollments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    enrolled_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_course_enrollments (course_id, student_id),
    KEY ix_course_enrollments_student (student_id),
    CONSTRAINT fk_course_enrollments_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_course_enrollments_student FOREIGN KEY (student_id)
        REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 学习模块
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS learning_progress (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    lesson_id BIGINT NOT NULL,
    position_seconds INT NOT NULL DEFAULT 0,
    watched_seconds INT NOT NULL DEFAULT 0,
    duration_seconds INT NOT NULL DEFAULT 0,
    completed TINYINT(1) NOT NULL DEFAULT 0,
    last_studied_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_learning_progress (student_id, lesson_id),
    KEY ix_learning_progress_course (student_id, course_id),
    CONSTRAINT fk_learning_progress_student FOREIGN KEY (student_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_learning_progress_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_learning_progress_lesson FOREIGN KEY (lesson_id)
        REFERENCES course_lessons (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS learning_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    lesson_id BIGINT NOT NULL,
    started_at DATETIME NOT NULL,
    ended_at DATETIME NOT NULL,
    duration_seconds INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY ix_learning_sessions_student_time (student_id, started_at),
    KEY ix_learning_sessions_course (student_id, course_id),
    CONSTRAINT fk_learning_sessions_student FOREIGN KEY (student_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_learning_sessions_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_learning_sessions_lesson FOREIGN KEY (lesson_id)
        REFERENCES course_lessons (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS learning_watch_segments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    lesson_id BIGINT NOT NULL,
    start_second INT NOT NULL,
    end_second INT NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_watch_segments_student_lesson (student_id, lesson_id),
    CONSTRAINT fk_watch_segments_student FOREIGN KEY (student_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_watch_segments_lesson FOREIGN KEY (lesson_id)
        REFERENCES course_lessons (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS resource_completion (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    resource_id BIGINT NOT NULL,
    completed_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_resource_completion (student_id, resource_id),
    CONSTRAINT fk_resource_completion_student FOREIGN KEY (student_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_resource_completion_resource FOREIGN KEY (resource_id)
        REFERENCES course_resources (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 考试模块
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS questions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    question_type VARCHAR(16) NOT NULL,
    stem TEXT NOT NULL,
    analysis TEXT DEFAULT NULL,
    knowledge_tag VARCHAR(64) DEFAULT NULL,
    score INT NOT NULL DEFAULT 5,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_questions_course (course_id),
    CONSTRAINT fk_questions_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_questions_teacher FOREIGN KEY (teacher_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_questions_type CHECK (
        question_type IN ('single', 'multiple', 'judge', 'blank', 'short'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS question_options (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_id BIGINT NOT NULL,
    option_key VARCHAR(16) NOT NULL,
    content VARCHAR(512) NOT NULL,
    is_correct TINYINT(1) NOT NULL DEFAULT 0,
    sort_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_question_options (question_id, option_key),
    CONSTRAINT fk_question_options_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS exams (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    description TEXT DEFAULT NULL,
    exam_type VARCHAR(16) NOT NULL DEFAULT 'formal',
    duration_minutes INT NOT NULL DEFAULT 30,
    total_score INT NOT NULL DEFAULT 100,
    pass_score INT NOT NULL DEFAULT 60,
    max_attempts INT NOT NULL DEFAULT 1,
    status VARCHAR(16) NOT NULL DEFAULT 'draft',
    result_released TINYINT(1) NOT NULL DEFAULT 0,
    start_at DATETIME DEFAULT NULL,
    end_at DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_exams_course_status (course_id, status),
    CONSTRAINT fk_exams_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_exams_teacher FOREIGN KEY (teacher_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_exams_type CHECK (exam_type IN ('practice', 'formal')),
    CONSTRAINT ck_exams_status CHECK (status IN ('draft', 'published', 'closed'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS exam_questions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    exam_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    score INT NOT NULL DEFAULT 5,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_questions (exam_id, question_id),
    UNIQUE KEY uq_exam_questions_order (exam_id, sort_order),
    CONSTRAINT fk_exam_questions_exam FOREIGN KEY (exam_id)
        REFERENCES exams (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_questions_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS exam_attempts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    exam_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    attempt_no INT NOT NULL DEFAULT 1,
    status VARCHAR(16) NOT NULL DEFAULT 'in_progress',
    started_at DATETIME NOT NULL,
    deadline_at DATETIME NOT NULL,
    submitted_at DATETIME DEFAULT NULL,
    objective_score INT NOT NULL DEFAULT 0,
    subjective_score INT DEFAULT NULL,
    total_score INT DEFAULT NULL,
    graded TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_attempts (exam_id, student_id, attempt_no),
    KEY ix_exam_attempts_student (student_id, status),
    CONSTRAINT fk_exam_attempts_exam FOREIGN KEY (exam_id)
        REFERENCES exams (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_attempts_student FOREIGN KEY (student_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_exam_attempts_status CHECK (
        status IN ('in_progress', 'submitted', 'expired'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS exam_answers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    attempt_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    answer_text TEXT DEFAULT NULL,
    is_correct TINYINT(1) DEFAULT NULL,
    score INT DEFAULT NULL,
    graded TINYINT(1) NOT NULL DEFAULT 0,
    answered_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_answers (attempt_id, question_id),
    CONSTRAINT fk_exam_answers_attempt FOREIGN KEY (attempt_id)
        REFERENCES exam_attempts (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_answers_question FOREIGN KEY (question_id)
        REFERENCES questions (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 互动模块
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS discussions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    category VARCHAR(16) NOT NULL DEFAULT '讨论',
    content TEXT NOT NULL,
    reply_count INT NOT NULL DEFAULT 0,
    like_count INT NOT NULL DEFAULT 0,
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_discussions_course_time (course_id, created_at),
    KEY ix_discussions_author (author_id),
    CONSTRAINT fk_discussions_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_discussions_author FOREIGN KEY (author_id)
        REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS discussion_replies (
    id BIGINT NOT NULL AUTO_INCREMENT,
    discussion_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    like_count INT NOT NULL DEFAULT 0,
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_discussion_replies_discussion (discussion_id, created_at),
    CONSTRAINT fk_discussion_replies_discussion FOREIGN KEY (discussion_id)
        REFERENCES discussions (id) ON DELETE CASCADE,
    CONSTRAINT fk_discussion_replies_author FOREIGN KEY (author_id)
        REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS discussion_likes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    discussion_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_discussion_likes (discussion_id, user_id),
    CONSTRAINT fk_discussion_likes_discussion FOREIGN KEY (discussion_id)
        REFERENCES discussions (id) ON DELETE CASCADE,
    CONSTRAINT fk_discussion_likes_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS announcements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT DEFAULT NULL,
    author_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    published_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_announcements_published (published_at),
    KEY ix_announcements_course (course_id),
    CONSTRAINT fk_announcements_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_announcements_author FOREIGN KEY (author_id)
        REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 扩展模块
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_interests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_user_interests (user_id, category_id),
    CONSTRAINT fk_user_interests_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_interests_category FOREIGN KEY (category_id)
        REFERENCES course_categories (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS live_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT DEFAULT NULL,
    stream_url VARCHAR(512) DEFAULT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'scheduled',
    scheduled_start DATETIME NOT NULL,
    started_at DATETIME DEFAULT NULL,
    ended_at DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_live_sessions_course_time (course_id, scheduled_start),
    CONSTRAINT fk_live_sessions_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_live_sessions_teacher FOREIGN KEY (teacher_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_live_sessions_status CHECK (
        status IN ('scheduled', 'live', 'ended'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS ai_conversations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    course_id BIGINT DEFAULT NULL,
    lesson_id BIGINT DEFAULT NULL,
    title VARCHAR(255) DEFAULT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_ai_conversations_user (user_id, updated_at),
    CONSTRAINT fk_ai_conversations_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_conversations_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE SET NULL,
    CONSTRAINT fk_ai_conversations_lesson FOREIGN KEY (lesson_id)
        REFERENCES course_lessons (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS ai_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    role VARCHAR(16) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_ai_messages_conversation (conversation_id, id),
    CONSTRAINT fk_ai_messages_conversation FOREIGN KEY (conversation_id)
        REFERENCES ai_conversations (id) ON DELETE CASCADE,
    CONSTRAINT ck_ai_messages_role CHECK (role IN ('user', 'assistant'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 个人中心辅助表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS student_profiles (
    user_id BIGINT NOT NULL,
    nickname VARCHAR(64) DEFAULT NULL,
    real_name VARCHAR(64) DEFAULT NULL,
    school VARCHAR(128) DEFAULT NULL,
    major VARCHAR(128) DEFAULT NULL,
    student_number VARCHAR(64) DEFAULT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_student_profiles_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS favorites (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    lesson_id BIGINT DEFAULT NULL,
    resource_id BIGINT DEFAULT NULL,
    title VARCHAR(255) NOT NULL,
    summary VARCHAR(512) DEFAULT NULL,
    withdrawn TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_favorites_student (student_id, updated_at),
    CONSTRAINT fk_favorites_student FOREIGN KEY (student_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_favorites_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS notes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    lesson_id BIGINT DEFAULT NULL,
    content TEXT NOT NULL,
    withdrawn TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_notes_student (student_id, updated_at),
    CONSTRAINT fk_notes_student FOREIGN KEY (student_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_notes_course FOREIGN KEY (course_id)
        REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_notes_lesson FOREIGN KEY (lesson_id)
        REFERENCES course_lessons (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- 填空 / 简答的参考答案键（ANSWER / REFERENCE）超过 4 个字符，这里兼容早期建表结果
ALTER TABLE question_options MODIFY COLUMN option_key VARCHAR(16) NOT NULL;

INSERT IGNORE INTO schema_migrations (version, description, applied_at)
VALUES ('V002', 'student business: courses / learning / exams / discussions / live / ai',
        UTC_TIMESTAMP());
