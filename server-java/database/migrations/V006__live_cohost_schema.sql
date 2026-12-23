-- =====================================================================
-- V006：直播连麦申请表
--
-- 用途：学生申请上麦、教师审批；同一房间支持多人同时连麦。
-- 状态：pending 待审批 / approved 已接通 / rejected 已拒绝 / ended 已结束
-- 连麦流ID：{room_id}_cohost_{user_id}，由学生推流、教师拉流。
--
-- 说明：仅 CREATE TABLE IF NOT EXISTS，可重复执行，不修改已有数据。
-- =====================================================================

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
