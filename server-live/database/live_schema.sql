-- =====================================================================
-- 知行课堂 SmartLearning — 直播后端建表脚本
--
-- 执行方式（建议使用迁移账号 smartlearning_migrator）：
--   mysql -h 127.0.0.1 -P 3306 -u smartlearning_migrator -p smartlearning < live_schema.sql
--
-- 说明：
--   * 全部使用 CREATE TABLE IF NOT EXISTS，可安全重复执行，不会删除已有数据；
--   * 时间字段统一保存 UTC 时间；
--   * 直播权限校验依赖课程归属（course.teacher_id）与学生订阅关系（course_enrollment）；
--     如果项目中已有课程/选课表，只需调整 CourseMapper / CourseEnrollmentMapper 的
--     @TableName 与字段映射即可，无需改 LiveRoomService 业务逻辑。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 直播间表（本次需求核心表）
-- status：0 未开播 / 1 直播中 / 2 已结束
-- room_id 为 ZEGO Express 房间号，同时用于客户端加入房间与生成 Token
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS live_room (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    room_id     VARCHAR(64)  NOT NULL COMMENT '直播间业务ID（ZEGO 房间号，全局唯一）',
    course_id   VARCHAR(64)  NOT NULL COMMENT '所属课程ID（对应客户端稳定课程ID，如 course-1001）',
    teacher_id  BIGINT       NOT NULL COMMENT '创建/授课教师用户ID（关联 users.id）',
    title       VARCHAR(128) NOT NULL COMMENT '直播间标题',
    status      TINYINT      NOT NULL DEFAULT 0 COMMENT '直播状态：0-未开播，1-直播中，2-已结束',
    create_time DATETIME     NOT NULL COMMENT '创建时间（UTC）',
    start_time  DATETIME     DEFAULT NULL COMMENT '开播时间（UTC）',
    end_time    DATETIME     DEFAULT NULL COMMENT '结束时间（UTC）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_live_room_room_id (room_id),
    KEY idx_live_room_course_id (course_id),
    KEY idx_live_room_teacher_id (teacher_id),
    KEY idx_live_room_status (status),
    CONSTRAINT ck_live_room_status CHECK (status IN (0, 1, 2))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '知行课堂直播间表';

-- ---------------------------------------------------------------------
-- 直播弹幕消息表（跨设备实时弹幕：REST 落库 + WebSocket 推送）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS live_message (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    room_id     VARCHAR(64)  NOT NULL COMMENT '直播间业务ID（关联 live_room.room_id）',
    user_id     BIGINT       NOT NULL COMMENT '发送者用户ID（关联 users.id）',
    user_name   VARCHAR(64)  NOT NULL COMMENT '发送者昵称快照',
    role        VARCHAR(16)  NOT NULL COMMENT '发送者角色：teacher / student',
    content     VARCHAR(500) NOT NULL COMMENT '弹幕内容',
    create_time DATETIME     NOT NULL COMMENT '发送时间（UTC）',
    PRIMARY KEY (id),
    KEY idx_live_message_room_id_id (room_id, id),
    KEY idx_live_message_user_id (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '知行课堂直播弹幕消息表';

-- ---------------------------------------------------------------------
-- 连麦申请表（学生申请上麦，教师审批；多人可同时连麦，各自一条记录）
-- status：pending 待审批 / approved 已接通 / rejected 已拒绝 / ended 已结束
-- stream_id 为连麦流ID：{room_id}_cohost_{user_id}，由学生推流、教师拉流
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS live_cohost_request (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    room_id      VARCHAR(64)  NOT NULL COMMENT '直播间业务ID（关联 live_room.room_id）',
    user_id      BIGINT       NOT NULL COMMENT '申请学生用户ID（关联 users.id）',
    user_name    VARCHAR(64)  NOT NULL COMMENT '学生昵称快照',
    stream_id    VARCHAR(128) NOT NULL COMMENT '连麦流ID：{room_id}_cohost_{user_id}',
    status       VARCHAR(16)  NOT NULL DEFAULT 'pending' COMMENT '状态：pending/approved/rejected/ended',
    create_time  DATETIME     NOT NULL COMMENT '申请时间（UTC）',
    update_time  DATETIME     NOT NULL COMMENT '状态更新时间（UTC）',
    PRIMARY KEY (id),
    KEY idx_cohost_room_status (room_id, status),
    KEY idx_cohost_room_user (room_id, user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '知行课堂直播连麦申请表';

-- ---------------------------------------------------------------------
-- 课程表（直播课程权限校验用：教师只能为自己名下课程创建直播间）
-- 若已有课程模块表，请按其真实表结构调整实体映射
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS course (
    id          VARCHAR(64)  NOT NULL COMMENT '课程ID（稳定字符串ID，对应客户端 courseId）',
    title       VARCHAR(128) NOT NULL COMMENT '课程名称',
    teacher_id  BIGINT       NOT NULL COMMENT '授课教师用户ID（关联 users.id）',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '课程状态：1-正常，0-下架',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（UTC）',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间（UTC）',
    PRIMARY KEY (id),
    KEY idx_course_teacher_id (teacher_id),
    KEY idx_course_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '课程表（直播权限校验用）';

-- ---------------------------------------------------------------------
-- 课程订阅关系表（直播观看权限校验用：学生只能观看已订阅课程的直播）
-- status：1 有效订阅 / 0 已取消
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS course_enrollment (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    course_id   VARCHAR(64) NOT NULL COMMENT '课程ID（关联 course.id）',
    student_id  BIGINT      NOT NULL COMMENT '学生用户ID（关联 users.id）',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '订阅状态：1-有效，0-已取消',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '订阅时间（UTC）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_course_enrollment_course_student (course_id, student_id),
    KEY idx_course_enrollment_student (student_id),
    KEY idx_course_enrollment_course (course_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '课程订阅关系表（直播权限校验用）';

-- =====================================================================
-- 本地演示数据（仅用于本地开发/答辩演示，可重复执行）
-- 依赖认证后端 seed.sql 中的 demo_teacher / demo_student 账号
-- =====================================================================
INSERT INTO course (id, title, teacher_id, status, created_at, updated_at)
SELECT 'course-1001', 'Kotlin 从入门到实战', u.id, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM users u
WHERE u.username = 'demo_teacher'
  AND NOT EXISTS (SELECT 1 FROM course c WHERE c.id = 'course-1001');

INSERT INTO course (id, title, teacher_id, status, created_at, updated_at)
SELECT 'course-2001', 'Android 应用开发实战', u.id, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM users u
WHERE u.username = 'demo_teacher'
  AND NOT EXISTS (SELECT 1 FROM course c WHERE c.id = 'course-2001');

INSERT INTO course (id, title, teacher_id, status, created_at, updated_at)
SELECT 'course-2002', 'Kotlin 协程进阶', u.id, 1, UTC_TIMESTAMP(), UTC_TIMESTAMP()
FROM users u
WHERE u.username = 'demo_teacher'
  AND NOT EXISTS (SELECT 1 FROM course c WHERE c.id = 'course-2002');

INSERT INTO course_enrollment (course_id, student_id, status, create_time)
SELECT 'course-1001', u.id, 1, UTC_TIMESTAMP()
FROM users u
WHERE u.username = 'demo_student'
  AND NOT EXISTS (
      SELECT 1 FROM course_enrollment e
      WHERE e.course_id = 'course-1001' AND e.student_id = u.id
  );

INSERT INTO course_enrollment (course_id, student_id, status, create_time)
SELECT 'course-2001', u.id, 1, UTC_TIMESTAMP()
FROM users u
WHERE u.username = 'demo_student'
  AND NOT EXISTS (
      SELECT 1 FROM course_enrollment e
      WHERE e.course_id = 'course-2001' AND e.student_id = u.id
  );
