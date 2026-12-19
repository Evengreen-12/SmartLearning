package com.zhixing.smartlearning.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 推荐预计算结果 DAO：定时任务写入，接口请求只读，保证响应速度。
 */
public final class RecommendationDao {

    private RecommendationDao() {
    }

    public record RecommendationItem(long courseId, double score, String source, String reason) {
    }

    /** 覆盖写入某用户的推荐候选集（先清空该用户旧结果，保证结果与最近一次计算一致）。 */
    public static void replaceUserRecommendations(Connection connection, long userId,
                                                  List<RecommendationItem> items) throws SQLException {
        String delete = "DELETE FROM course_recommendations WHERE user_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(delete)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }
        String insert = "INSERT INTO course_recommendations (user_id, course_id, score, source, "
                + "reason) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(insert)) {
            for (RecommendationItem item : items) {
                ps.setLong(1, userId);
                ps.setLong(2, item.courseId());
                ps.setDouble(3, item.score());
                ps.setString(4, item.source());
                ps.setString(5, item.reason());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public static List<RecommendationItem> listForUser(Connection connection, long userId)
            throws SQLException {
        String sql = "SELECT course_id, score, source, reason FROM course_recommendations "
                + "WHERE user_id = ? ORDER BY score DESC LIMIT 4";
        List<RecommendationItem> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new RecommendationItem(rs.getLong("course_id"),
                            rs.getDouble("score"), rs.getString("source"),
                            rs.getString("reason")));
                }
            }
        }
        return result;
    }

    /** 热门课程兜底：按选课人数降序的已发布课程。 */
    public static List<Map.Entry<Long, Integer>> listPopularCourses(Connection connection, int limit)
            throws SQLException {
        String sql = "SELECT c.id, COUNT(en.student_id) AS learners FROM courses c "
                + "LEFT JOIN course_enrollments en ON en.course_id = c.id "
                + "WHERE c.status = 'published' GROUP BY c.id "
                + "ORDER BY learners DESC, c.popularity DESC, c.id DESC LIMIT ?";
        List<Map.Entry<Long, Integer>> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new HashMap.SimpleEntry<>(rs.getLong("id"),
                            rs.getInt("learners")));
                }
            }
        }
        return result;
    }
}
