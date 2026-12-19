package com.zhixing.smartlearning.dao;

import com.zhixing.smartlearning.util.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学习进度、学习时长、观看区间与学情聚合的 JDBC 数据访问。
 */
public final class LearningDao {

    private LearningDao() {
    }

    public record ProgressRow(int positionSeconds, int watchedSeconds, int durationSeconds,
                              boolean completed, LocalDateTime lastStudiedAt) {
    }

    public record SessionRow(long id, long courseId, String courseTitle, long lessonId,
                             String lessonTitle, LocalDateTime startedAt, int durationSeconds) {
    }

    public static ProgressRow findProgress(Connection connection, long studentId, long lessonId)
            throws SQLException {
        String sql = "SELECT position_seconds, watched_seconds, duration_seconds, completed, "
                + "last_studied_at FROM learning_progress WHERE student_id = ? AND lesson_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, lessonId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new ProgressRow(rs.getInt("position_seconds"), rs.getInt("watched_seconds"),
                        rs.getInt("duration_seconds"), rs.getBoolean("completed"),
                        rs.getObject("last_studied_at", LocalDateTime.class));
            }
        }
    }

    /** 保存进度（同一学生同一课时唯一），返回到最新进度。 */
    public static ProgressRow saveProgress(Connection connection, long studentId, long courseId,
                                           long lessonId, int positionSeconds, int durationSeconds,
                                           boolean completed) throws SQLException {
        String sql = "INSERT INTO learning_progress (student_id, course_id, lesson_id, "
                + "position_seconds, watched_seconds, duration_seconds, completed, last_studied_at, "
                + "created_at, updated_at) VALUES (?, ?, ?, ?, 0, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE position_seconds = VALUES(position_seconds), "
                + "duration_seconds = VALUES(duration_seconds), "
                + "completed = GREATEST(completed, VALUES(completed)), "
                + "last_studied_at = VALUES(last_studied_at), updated_at = VALUES(updated_at)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            ps.setLong(3, lessonId);
            ps.setInt(4, positionSeconds);
            ps.setInt(5, durationSeconds);
            ps.setBoolean(6, completed);
            ps.setObject(7, now);
            ps.setObject(8, now);
            ps.setObject(9, now);
            ps.executeUpdate();
        }
        ProgressRow row = findProgress(connection, studentId, lessonId);
        return row == null ? new ProgressRow(positionSeconds, 0, durationSeconds, completed, now) : row;
    }

    public static void addWatchSegments(Connection connection, long studentId, long lessonId,
                                        List<int[]> segments) throws SQLException {
        if (segments.isEmpty()) {
            return;
        }
        String sql = "INSERT INTO learning_watch_segments (student_id, lesson_id, start_second, "
                + "end_second, created_at) VALUES (?, ?, ?, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int[] segment : segments) {
                ps.setLong(1, studentId);
                ps.setLong(2, lessonId);
                ps.setInt(3, segment[0]);
                ps.setInt(4, segment[1]);
                ps.setObject(5, now);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** 计算该学生在该课时已覆盖的有效观看秒数（区间并集）。 */
    public static int coveredSeconds(Connection connection, long studentId, long lessonId)
            throws SQLException {
        String sql = "SELECT start_second, end_second FROM learning_watch_segments "
                + "WHERE student_id = ? AND lesson_id = ? ORDER BY start_second";
        List<int[]> segments = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, lessonId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    segments.add(new int[]{rs.getInt(1), rs.getInt(2)});
                }
            }
        }
        if (segments.isEmpty()) {
            return 0;
        }
        int covered = 0;
        int start = segments.get(0)[0];
        int end = segments.get(0)[1];
        for (int i = 1; i < segments.size(); i++) {
            int[] current = segments.get(i);
            if (current[0] <= end) {
                end = Math.max(end, current[1]);
            } else {
                covered += Math.max(0, end - start);
                start = current[0];
                end = current[1];
            }
        }
        covered += Math.max(0, end - start);
        return covered;
    }

    public static void updateWatchedSeconds(Connection connection, long studentId, long lessonId,
                                            int watchedSeconds, boolean completed)
            throws SQLException {
        String sql = "UPDATE learning_progress SET watched_seconds = ?, "
                + "completed = GREATEST(completed, ?), updated_at = ? "
                + "WHERE student_id = ? AND lesson_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, watchedSeconds);
            ps.setBoolean(2, completed);
            ps.setObject(3, TimeUtil.utcNow());
            ps.setLong(4, studentId);
            ps.setLong(5, lessonId);
            ps.executeUpdate();
        }
    }

    /** 记录一次有效学习会话（用于学习时长与活跃统计）。 */
    public static void recordSession(Connection connection, long studentId, long courseId,
                                     long lessonId, int durationSeconds) throws SQLException {
        if (durationSeconds <= 0) {
            return;
        }
        LocalDateTime now = TimeUtil.utcNow();
        String sql = "INSERT INTO learning_sessions (student_id, course_id, lesson_id, started_at, "
                + "ended_at, duration_seconds) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            ps.setLong(3, lessonId);
            ps.setObject(4, now.minusSeconds(durationSeconds));
            ps.setObject(5, now);
            ps.setInt(6, durationSeconds);
            ps.executeUpdate();
        }
    }

    public static void completeResource(Connection connection, long studentId, long resourceId)
            throws SQLException {
        String sql = "INSERT IGNORE INTO resource_completion (student_id, resource_id, completed_at) "
                + "VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, resourceId);
            ps.setObject(3, TimeUtil.utcNow());
            ps.executeUpdate();
        }
    }

    public static boolean resourceExistsInCourse(Connection connection, long resourceId,
                                                 long courseId) throws SQLException {
        String sql = "SELECT 1 FROM course_resources WHERE id = ? AND course_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, resourceId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 继续学习：最近未完成的课时；没有未完成课时则返回最近学习记录。 */
    public record ContinueRow(long courseId, String courseTitle, String chapterTitle, long lessonId,
                              String lessonTitle, int positionSeconds, int durationSeconds,
                              int progressPercent) {
    }

    public static ContinueRow findContinueLearning(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT lp.course_id, c.title AS course_title, ch.title AS chapter_title, "
                + "lp.lesson_id, l.title AS lesson_title, lp.position_seconds, "
                + "COALESCE(NULLIF(lp.duration_seconds, 0), l.duration_seconds) AS duration_seconds "
                + "FROM learning_progress lp "
                + "JOIN course_lessons l ON l.id = lp.lesson_id "
                + "JOIN course_chapters ch ON ch.id = l.chapter_id "
                + "JOIN courses c ON c.id = lp.course_id "
                + "WHERE lp.student_id = ? ORDER BY lp.completed ASC, lp.last_studied_at DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                int position = rs.getInt("position_seconds");
                int duration = rs.getInt("duration_seconds");
                int percent = duration > 0 ? Math.min(100, position * 100 / duration) : 0;
                return new ContinueRow(rs.getLong("course_id"), rs.getString("course_title"),
                        rs.getString("chapter_title"), rs.getLong("lesson_id"),
                        rs.getString("lesson_title"), position, duration, percent);
            }
        }
    }

    // ------------------------------------------------------------------
    // 学情统计
    // ------------------------------------------------------------------
    public static List<SessionRow> listSessions(Connection connection, long studentId, Long courseId,
                                                LocalDateTime from) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT s.id, s.course_id, c.title AS course_title, s.lesson_id, "
                        + "l.title AS lesson_title, s.started_at, s.duration_seconds "
                        + "FROM learning_sessions s "
                        + "JOIN courses c ON c.id = s.course_id "
                        + "JOIN course_lessons l ON l.id = s.lesson_id "
                        + "WHERE s.student_id = ? AND s.duration_seconds > 0 ");
        List<Object> params = new ArrayList<>();
        params.add(studentId);
        if (courseId != null) {
            sql.append("AND s.course_id = ? ");
            params.add(courseId);
        }
        if (from != null) {
            sql.append("AND s.started_at >= ? ");
            params.add(from);
        }
        sql.append("ORDER BY s.started_at DESC LIMIT 2000");

        List<SessionRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new SessionRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), rs.getLong("lesson_id"),
                            rs.getString("lesson_title"),
                            rs.getObject("started_at", LocalDateTime.class),
                            rs.getInt("duration_seconds")));
                }
            }
        }
        return result;
    }

    /** 每日学习分钟数（展示时区日期键）。 */
    public static Map<String, Integer> dailyMinutes(Connection connection, long studentId,
                                                    Long courseId, LocalDateTime from)
            throws SQLException {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (SessionRow row : listSessions(connection, studentId, courseId, from)) {
            String key = TimeUtil.toDateKey(row.startedAt());
            result.merge(key, Math.max(0, row.durationSeconds() / 60), Integer::sum);
        }
        return result;
    }

    public static int totalMinutes(Connection connection, long studentId, Long courseId,
                                   LocalDateTime from) throws SQLException {
        return listSessions(connection, studentId, courseId, from).stream()
                .mapToInt(SessionRow::durationSeconds).sum() / 60;
    }

    public static Map<Long, Integer> minutesByCourse(Connection connection, long studentId,
                                                     LocalDateTime from) throws SQLException {
        Map<Long, Integer> result = new LinkedHashMap<>();
        for (SessionRow row : listSessions(connection, studentId, null, from)) {
            result.merge(row.courseId(), Math.max(0, row.durationSeconds() / 60), Integer::sum);
        }
        return result;
    }

    /** 连续学习天数（从今天或昨天向前连续计数）。 */
    public static int streakDays(Connection connection, long studentId) throws SQLException {
        Map<String, Integer> daily = dailyMinutes(connection, studentId, null, null);
        int streak = 0;
        java.time.LocalDate cursor = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai"));
        if (!daily.containsKey(cursor.toString()) || daily.get(cursor.toString()) <= 0) {
            cursor = cursor.minusDays(1);
        }
        while (daily.getOrDefault(cursor.toString(), 0) > 0) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    /** 课程整体完成百分比（按已完成课时数 / 总课时数）。 */
    public static int courseProgressPercent(Connection connection, long studentId, long courseId)
            throws SQLException {
        String sql = "SELECT COUNT(*) AS total, "
                + "SUM(CASE WHEN lp.completed = TRUE THEN 1 ELSE 0 END) AS done "
                + "FROM course_lessons l LEFT JOIN learning_progress lp "
                + "ON lp.lesson_id = l.id AND lp.student_id = ? WHERE l.course_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return 0;
                }
                int total = rs.getInt("total");
                int done = rs.getInt("done");
                return total > 0 ? done * 100 / total : 0;
            }
        }
    }

    public static int completedCourses(Connection connection, long studentId) throws SQLException {
        SetHolder holder = new SetHolder();
        String sql = "SELECT e.course_id FROM course_enrollments e WHERE e.student_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long courseId = rs.getLong(1);
                    int percent = courseProgressPercent(connection, studentId, courseId);
                    if (percent >= 100) {
                        holder.count++;
                    }
                }
            }
        }
        return holder.count;
    }

    public record UnfinishedRow(long lessonId, String chapterTitle, String lessonTitle,
                                int positionSeconds, int durationSeconds) {
    }

    /** 未完成课时（按最近学习时间倒序）。 */
    public static List<UnfinishedRow> listUnfinished(Connection connection, long studentId,
                                                     long courseId, int limit) throws SQLException {
        String sql = "SELECT lp.lesson_id, ch.title AS chapter_title, l.title AS lesson_title, "
                + "lp.position_seconds, COALESCE(NULLIF(lp.duration_seconds, 0), l.duration_seconds) "
                + "AS duration_seconds FROM learning_progress lp "
                + "JOIN course_lessons l ON l.id = lp.lesson_id "
                + "JOIN course_chapters ch ON ch.id = l.chapter_id "
                + "WHERE lp.student_id = ? AND lp.course_id = ? AND lp.completed = FALSE "
                + "ORDER BY lp.last_studied_at DESC LIMIT ?";
        List<UnfinishedRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            ps.setInt(3, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new UnfinishedRow(rs.getLong("lesson_id"),
                            rs.getString("chapter_title"), rs.getString("lesson_title"),
                            rs.getInt("position_seconds"), rs.getInt("duration_seconds")));
                }
            }
        }
        return result;
    }


    private static final class SetHolder {
        private int count;
    }
}
