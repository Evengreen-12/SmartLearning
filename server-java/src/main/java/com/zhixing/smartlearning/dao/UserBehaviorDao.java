package com.zhixing.smartlearning.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 用户行为日志 DAO：协同过滤的数据源。
 *
 * <p>行为类型与隐式评分权重（完成课时最高、浏览最低，其余介于两者之间）：
 * browse=浏览课程(1.0)、view_video=进入视频学习(2.0)、favorite=收藏课程(3.0)、
 * complete_lesson=完成课时(4.0)、exam_submit=考试提交(5.0)。
 * 收藏的权重高于"看了但没学完"的轻度行为、低于"真学完/真交卷"的强行为，
 * 用于把学生的主动兴趣偏好带进推荐。为防止刷分，同一用户对同一课程的同类行为在时间窗口内只记录一次。</p>
 */
public final class UserBehaviorDao {

    private UserBehaviorDao() {
    }

    public static final String TYPE_BROWSE = "browse";
    public static final String TYPE_VIEW_VIDEO = "view_video";
    public static final String TYPE_FAVORITE = "favorite";
    public static final String TYPE_COMPLETE_LESSON = "complete_lesson";
    public static final String TYPE_EXAM_SUBMIT = "exam_submit";

    /** 各行为的隐式评分权重。 */
    public static double weightOf(String behaviorType) {
        return switch (behaviorType) {
            case TYPE_VIEW_VIDEO -> 2.0;//看视频 2
            case TYPE_FAVORITE -> 3.0;//收藏课程 3
            case TYPE_COMPLETE_LESSON -> 4.0;//完成课时 4
            case TYPE_EXAM_SUBMIT -> 5.0;//交卷 5
            case TYPE_BROWSE -> 1.0; //浏览 1
            default -> 0.0;
        };
    }

    /** 记录行为；同用户同课程同类型在 {@code dedupeHours} 小时内只记一次，避免刷分。 */
    public static void record(Connection connection, long userId, long courseId,
                              String behaviorType, int dedupeHours) throws SQLException {
        if (weightOf(behaviorType) <= 0) {
            return;
        }
        // 先查后插：避免依赖 MySQL/H2 对 INSERT...SELECT 的语法差异
        java.sql.Timestamp threshold = java.sql.Timestamp.valueOf(
                java.time.LocalDateTime.now().minusHours(Math.max(1, dedupeHours)));
        String existsSql = "SELECT COUNT(*) FROM user_behavior_log WHERE user_id = ? "
                + "AND course_id = ? AND behavior_type = ? AND created_at > ?";
        try (PreparedStatement ps = connection.prepareStatement(existsSql)) {
            ps.setLong(1, userId);
            ps.setLong(2, courseId);
            ps.setString(3, behaviorType);
            ps.setTimestamp(4, threshold);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                if (rs.getInt(1) > 0) {
                    return;
                }
            }
        }
        String insertSql = "INSERT INTO user_behavior_log (user_id, course_id, behavior_type, "
                + "weight, created_at) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(insertSql)) {
            ps.setLong(1, userId);
            ps.setLong(2, courseId);
            ps.setString(3, behaviorType);
            ps.setDouble(4, weightOf(behaviorType));
            ps.setTimestamp(5, new java.sql.Timestamp(System.currentTimeMillis()));
            ps.executeUpdate();
        }
    }

    /**
     * 用户 - 课程隐式评分矩阵：map[userId] -> map[courseId] -> 累计权重。
     * 全量构建，由定时任务调用，接口请求不触发本查询。
     */
    //第一步：构建评分矩阵，矩阵里一个格子 = 某人对某课的累计兴趣强度。
    public static Map<Long, Map<Long, Double>> loadRatingMatrix(Connection connection)
            throws SQLException {
        String sql = "SELECT user_id, course_id, SUM(weight) AS score FROM user_behavior_log "
                + "GROUP BY user_id, course_id";
        Map<Long, Map<Long, Double>> matrix = new HashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                matrix.computeIfAbsent(rs.getLong("user_id"), k -> new HashMap<>())
                        .put(rs.getLong("course_id"), rs.getDouble("score"));
            }
        }
        return matrix;
    }

    /** 全部出现过的用户 id（定时任务按用户逐一预计算）。 */
    public static Set<Long> listActiveUserIds(Connection connection) throws SQLException {
        Set<Long> ids = new HashSet<>();
        String sql = "SELECT DISTINCT user_id FROM user_behavior_log";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ids.add(rs.getLong("user_id"));
            }
        }
        return ids;
    }
}


