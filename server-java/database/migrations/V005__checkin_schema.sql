-- 课堂签到（第二阶段新增）：签到场次 + 学生签到记录
-- 说明：场次绑定课程与教师，学生在开放时间窗口内签到，同一场次每人只能签一次。

CREATE TABLE IF NOT EXISTS checkin_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    start_at DATETIME NOT NULL,
    end_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY ix_checkin_sessions_course (course_id),
    KEY ix_checkin_sessions_teacher (teacher_id),
    CONSTRAINT fk_checkin_session_course FOREIGN KEY (course_id) REFERENCES courses (id) ON DELETE CASCADE,
    CONSTRAINT fk_checkin_session_teacher FOREIGN KEY (teacher_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS checkin_records (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    checked_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_checkin_record (session_id, student_id),
    KEY ix_checkin_records_student (student_id),
    CONSTRAINT fk_checkin_record_session FOREIGN KEY (session_id) REFERENCES checkin_sessions (id) ON DELETE CASCADE,
    CONSTRAINT fk_checkin_record_student FOREIGN KEY (student_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
