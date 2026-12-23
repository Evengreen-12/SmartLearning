package com.zhixing.smartlearning.dao;

import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.util.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人资料、兴趣、收藏、笔记、直播与 AI 会话的 JDBC 数据访问。
 */
public final class PortalDao {

    private PortalDao() {
    }

    public record ProfileRow(String nickname, String realName, String school, String major,
                             String studentNumber, String avatarUrl) {
    }

    public record FavoriteRow(long id, long courseId, String courseTitle, String title,
                              String summary, LocalDateTime updatedAt, boolean withdrawn) {
    }

    public record NoteRow(long id, long courseId, String courseTitle, Long lessonId,
                          String lessonTitle, String content, LocalDateTime updatedAt,
                          boolean withdrawn) {
    }

    public record PostRow(long id, long courseId, String courseTitle, String content,
                          int replyCount, int likeCount, LocalDateTime createdAt) {
    }

    public record LearningRecordRow(long id, String courseTitle, String lessonTitle,
                                    LocalDateTime studiedAt) {
    }

    public record LiveRow(long id, long courseId, String courseTitle, long teacherId,
                          String teacherName, String title, String description, String streamUrl,
                          String status, LocalDateTime scheduledStart) {
    }

    // ------------------------------------------------------------------
    // 个人资料
    // ------------------------------------------------------------------
    public static ProfileRow findProfile(Connection connection, long userId) throws SQLException {
        String sql = "SELECT sp.nickname, sp.real_name, sp.school, sp.major, sp.student_number, "
                + "u.avatar_url FROM users u LEFT JOIN student_profiles sp ON sp.user_id = u.id "
                + "WHERE u.id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new ProfileRow(rs.getString("nickname"), rs.getString("real_name"),
                        rs.getString("school"), rs.getString("major"),
                        rs.getString("student_number"), rs.getString("avatar_url"));
            }
        }
    }

    public static void upsertProfile(Connection connection, long userId, String nickname,
                                     String realName, String school, String major,
                                     String studentNumber, String avatarUrl) throws SQLException {
        String sql = "INSERT INTO student_profiles (user_id, nickname, real_name, school, major, "
                + "student_number, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE nickname = VALUES(nickname), "
                + "real_name = VALUES(real_name), school = VALUES(school), major = VALUES(major), "
                + "student_number = VALUES(student_number), updated_at = VALUES(updated_at)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setString(2, nickname);
            ps.setString(3, realName);
            ps.setString(4, school);
            ps.setString(5, major);
            ps.setString(6, studentNumber);
            ps.setObject(7, TimeUtil.utcNow());
            ps.executeUpdate();
        }
        if (avatarUrl != null && !avatarUrl.isBlank()) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE users SET avatar_url = ?, updated_at = ? WHERE id = ?")) {
                ps.setString(1, avatarUrl);
                ps.setObject(2, TimeUtil.utcNow());
                ps.setLong(3, userId);
                ps.executeUpdate();
            }
        }
    }

    // ------------------------------------------------------------------
    // 兴趣
    // ------------------------------------------------------------------
    public static List<Long> listInterestIds(Connection connection, long userId)
            throws SQLException {
        String sql = "SELECT category_id FROM user_interests WHERE user_id = ?";
        List<Long> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(rs.getLong(1));
                }
            }
        }
        return result;
    }

    public static List<com.zhixing.smartlearning.dto.business.CourseDtos.CategoryDto> listInterests(
            Connection connection, long userId) throws SQLException {
        String sql = "SELECT cc.id, cc.name FROM user_interests ui "
                + "JOIN course_categories cc ON cc.id = ui.category_id "
                + "WHERE ui.user_id = ? ORDER BY cc.sort_order";
        List<com.zhixing.smartlearning.dto.business.CourseDtos.CategoryDto> result =
                new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new com.zhixing.smartlearning.dto.business.CourseDtos.CategoryDto(
                            rs.getLong(1), rs.getString(2)));
                }
            }
        }
        return result;
    }

    public static void replaceInterests(Connection connection, long userId, List<Long> categoryIds)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM user_interests WHERE user_id = ?")) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }
        String sql = "INSERT INTO user_interests (user_id, category_id, created_at) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (Long categoryId : categoryIds) {
                ps.setLong(1, userId);
                ps.setLong(2, categoryId);
                ps.setObject(3, TimeUtil.utcNow());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    // ------------------------------------------------------------------
    // 学习资产
    // ------------------------------------------------------------------
    public static List<FavoriteRow> listFavorites(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT f.id, f.course_id, c.title AS course_title, f.title, f.summary, "
                + "f.updated_at, f.withdrawn FROM favorites f "
                + "JOIN courses c ON c.id = f.course_id WHERE f.student_id = ? "
                + "ORDER BY f.updated_at DESC";
        List<FavoriteRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new FavoriteRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), rs.getString("title"),
                            rs.getString("summary"),
                            rs.getObject("updated_at", LocalDateTime.class),
                            rs.getBoolean("withdrawn")));
                }
            }
        }
        return result;
    }

    public static void deleteFavorite(Connection connection, long studentId, long favoriteId)
            throws SQLException {
        String sql = "DELETE FROM favorites WHERE id = ? AND student_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, favoriteId);
            ps.setLong(2, studentId);
            if (ps.executeUpdate() == 0) {
                throw ApiException.notFound();
            }
        }
    }

    /** 取课程标题，用于收藏时补全标题；课程不存在返回 null。 */
    public static String courseTitle(Connection connection, long courseId) throws SQLException {
        String sql = "SELECT title FROM courses WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("title") : null;
            }
        }
    }

    /** 查某学生对某课程的收藏记录（含已撤回），用于收藏幂等与状态回显。 */
    public static FavoriteRow findFavoriteByCourse(Connection connection, long studentId,
                                                  long courseId) throws SQLException {
        String sql = "SELECT f.id, f.course_id, c.title AS course_title, f.title, f.summary, "
                + "f.updated_at, f.withdrawn FROM favorites f "
                + "JOIN courses c ON c.id = f.course_id "
                + "WHERE f.student_id = ? AND f.course_id = ? ORDER BY f.id LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new FavoriteRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), rs.getString("title"),
                            rs.getString("summary"),
                            rs.getObject("updated_at", LocalDateTime.class),
                            rs.getBoolean("withdrawn"));
                }
            }
        }
        return null;
    }

    /** 新增收藏记录，返回自增主键。 */
    public static long insertFavorite(Connection connection, long studentId, long courseId,
                                      String title, String summary, LocalDateTime now)
            throws SQLException {
        String sql = "INSERT INTO favorites (student_id, course_id, title, summary, "
                + "withdrawn, created_at, updated_at) VALUES (?, ?, ?, ?, 0, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql,
                java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            ps.setString(3, title);
            ps.setString(4, summary);
            ps.setObject(5, now);
            ps.setObject(6, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw ApiException.internal();
    }

    /** 复用旧记录：撤回状态复位并刷新标题/简介/时间。 */
    public static void restoreFavorite(Connection connection, long favoriteId, String title,
                                       String summary, LocalDateTime now) throws SQLException {
        String sql = "UPDATE favorites SET title = ?, summary = ?, withdrawn = 0, updated_at = ? "
                + "WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setString(2, summary);
            ps.setObject(3, now);
            ps.setLong(4, favoriteId);
            ps.executeUpdate();
        }
    }

    public static List<NoteRow> listNotes(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT n.id, n.course_id, c.title AS course_title, n.lesson_id, "
                + "l.title AS lesson_title, n.content, n.updated_at, n.withdrawn "
                + "FROM notes n JOIN courses c ON c.id = n.course_id "
                + "LEFT JOIN course_lessons l ON l.id = n.lesson_id "
                + "WHERE n.student_id = ? ORDER BY n.updated_at DESC";
        List<NoteRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new NoteRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), (Long) rs.getObject("lesson_id"),
                            rs.getString("lesson_title"), rs.getString("content"),
                            rs.getObject("updated_at", LocalDateTime.class),
                            rs.getBoolean("withdrawn")));
                }
            }
        }
        return result;
    }

    public static long saveNote(Connection connection, long studentId, Long noteId, long courseId,
                                Long lessonId, String content) throws SQLException {
        LocalDateTime now = TimeUtil.utcNow();
        if (noteId == null) {
            String sql = "INSERT INTO notes (student_id, course_id, lesson_id, content, withdrawn, "
                    + "created_at, updated_at) VALUES (?, ?, ?, ?, FALSE, ?, ?)";
            try (PreparedStatement ps = connection.prepareStatement(sql,
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, studentId);
                ps.setLong(2, courseId);
                if (lessonId == null) {
                    ps.setNull(3, java.sql.Types.BIGINT);
                } else {
                    ps.setLong(3, lessonId);
                }
                ps.setString(4, content);
                ps.setObject(5, now);
                ps.setObject(6, now);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    return keys.getLong(1);
                }
            }
        }
        String sql = "UPDATE notes SET course_id = ?, lesson_id = ?, content = ?, updated_at = ? "
                + "WHERE id = ? AND student_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            if (lessonId == null) {
                ps.setNull(2, java.sql.Types.BIGINT);
            } else {
                ps.setLong(2, lessonId);
            }
            ps.setString(3, content);
            ps.setObject(4, now);
            ps.setLong(5, noteId);
            ps.setLong(6, studentId);
            if (ps.executeUpdate() == 0) {
                throw ApiException.notFound();
            }
        }
        return noteId;
    }

    public static void deleteNote(Connection connection, long studentId, long noteId)
            throws SQLException {
        String sql = "DELETE FROM notes WHERE id = ? AND student_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, noteId);
            ps.setLong(2, studentId);
            if (ps.executeUpdate() == 0) {
                throw ApiException.notFound();
            }
        }
    }

    public static List<PostRow> listPosts(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT d.id, d.course_id, c.title AS course_title, d.content, d.reply_count, "
                + "d.like_count, d.created_at, d.deleted FROM discussions d "
                + "JOIN courses c ON c.id = d.course_id "
                + "WHERE d.author_id = ? ORDER BY d.created_at DESC";
        List<PostRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (rs.getBoolean("deleted")) {
                        continue;
                    }
                    result.add(new PostRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), rs.getString("content"),
                            rs.getInt("reply_count"), rs.getInt("like_count"),
                            rs.getObject("created_at", LocalDateTime.class)));
                }
            }
        }
        return result;
    }

    public static PostRow findPost(Connection connection, long studentId, long postId)
            throws SQLException {
        for (PostRow row : listPosts(connection, studentId)) {
            if (row.id() == postId) {
                return row;
            }
        }
        return null;
    }

    public static List<LearningRecordRow> listLearningRecords(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT lp.id, c.title AS course_title, l.title AS lesson_title, "
                + "lp.last_studied_at FROM learning_progress lp "
                + "JOIN courses c ON c.id = lp.course_id "
                + "JOIN course_lessons l ON l.id = lp.lesson_id "
                + "WHERE lp.student_id = ? ORDER BY lp.last_studied_at DESC LIMIT 100";
        List<LearningRecordRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new LearningRecordRow(rs.getLong("id"),
                            rs.getString("course_title"), rs.getString("lesson_title"),
                            rs.getObject("last_studied_at", LocalDateTime.class)));
                }
            }
        }
        return result;
    }

    // ------------------------------------------------------------------
    // 直播
    // ------------------------------------------------------------------
    public static List<LiveRow> listLiveSessions(Connection connection, long studentId, Long courseId)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT ls.id, ls.course_id, c.title AS course_title, ls.teacher_id, "
                        + "u.display_name AS teacher_name, ls.title, ls.description, ls.stream_url, "
                        + "ls.status, ls.scheduled_start FROM live_sessions ls "
                        + "JOIN courses c ON c.id = ls.course_id "
                        + "JOIN users u ON u.id = ls.teacher_id "
                        + "WHERE ls.course_id IN (SELECT course_id FROM course_enrollments "
                        + "WHERE student_id = ?) ");
        if (courseId != null) {
            sql.append("AND ls.course_id = ? ");
        }
        sql.append("ORDER BY ls.scheduled_start DESC");
        List<LiveRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            ps.setLong(1, studentId);
            if (courseId != null) {
                ps.setLong(2, courseId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new LiveRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), rs.getLong("teacher_id"),
                            rs.getString("teacher_name"), rs.getString("title"),
                            rs.getString("description"), rs.getString("stream_url"),
                            rs.getString("status"),
                            rs.getObject("scheduled_start", LocalDateTime.class)));
                }
            }
        }
        return result;
    }

    public static LiveRow findLive(Connection connection, long studentId, long liveId)
            throws SQLException {
        for (LiveRow row : listLiveSessions(connection, studentId, null)) {
            if (row.id() == liveId) {
                return row;
            }
        }
        return null;
    }

    public static long createLiveSession(Connection connection, long courseId, long teacherId,
                                         String title, String description, String streamUrl,
                                         LocalDateTime scheduledStart) throws SQLException {
        CourseDao.requireCourseOwner(connection, courseId, teacherId);
        String sql = "INSERT INTO live_sessions (course_id, teacher_id, title, description, "
                + "stream_url, status, scheduled_start, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, 'scheduled', ?, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, courseId);
            ps.setLong(2, teacherId);
            ps.setString(3, title);
            ps.setString(4, description);
            ps.setString(5, streamUrl);
            ps.setObject(6, scheduledStart);
            ps.setObject(7, now);
            ps.setObject(8, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public static void changeLiveStatus(Connection connection, long liveId, long teacherId,
                                        String status) throws SQLException {
        String sql = "UPDATE live_sessions SET status = ?, updated_at = ?, "
                + "started_at = CASE WHEN ? = 'live' AND started_at IS NULL THEN ? ELSE started_at END, "
                + "ended_at = CASE WHEN ? = 'ended' THEN ? ELSE ended_at END "
                + "WHERE id = ? AND teacher_id = ?";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setObject(2, now);
            ps.setString(3, status);
            ps.setObject(4, now);
            ps.setString(5, status);
            ps.setObject(6, now);
            ps.setLong(7, liveId);
            ps.setLong(8, teacherId);
            if (ps.executeUpdate() == 0) {
                throw ApiException.notCourseOwner();
            }
        }
    }

    // ------------------------------------------------------------------
    // AI 会话
    // ------------------------------------------------------------------
    public record ConversationRow(long id, long userId, Long courseId, Long lessonId,
                                  String title, LocalDateTime updatedAt) {
    }

    public static long createConversation(Connection connection, long userId, Long courseId,
                                          Long lessonId, String title) throws SQLException {
        String sql = "INSERT INTO ai_conversations (user_id, course_id, lesson_id, title, "
                + "created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, userId);
            if (courseId == null) {
                ps.setNull(2, java.sql.Types.BIGINT);
            } else {
                ps.setLong(2, courseId);
            }
            if (lessonId == null) {
                ps.setNull(3, java.sql.Types.BIGINT);
            } else {
                ps.setLong(3, lessonId);
            }
            ps.setString(4, title);
            ps.setObject(5, now);
            ps.setObject(6, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public static ConversationRow findConversation(Connection connection, long conversationId,
                                                   long userId) throws SQLException {
        String sql = "SELECT id, user_id, course_id, lesson_id, title, updated_at "
                + "FROM ai_conversations WHERE id = ? AND user_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, conversationId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new ConversationRow(rs.getLong("id"), rs.getLong("user_id"),
                        (Long) rs.getObject("course_id"), (Long) rs.getObject("lesson_id"),
                        rs.getString("title"),
                        rs.getObject("updated_at", LocalDateTime.class));
            }
        }
    }

    public static void appendMessage(Connection connection, long conversationId, String role,
                                     String content) throws SQLException {
        String sql = "INSERT INTO ai_messages (conversation_id, role, content, created_at) "
                + "VALUES (?, ?, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, conversationId);
            ps.setString(2, role);
            ps.setString(3, content);
            ps.setObject(4, now);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE ai_conversations SET updated_at = ? WHERE id = ?")) {
            ps.setObject(1, now);
            ps.setLong(2, conversationId);
            ps.executeUpdate();
        }
    }

    public record MessageRow(String role, String content, LocalDateTime createdAt) {
    }

    public static List<MessageRow> listMessages(Connection connection, long conversationId,
                                                int limit) throws SQLException {
        String sql = "SELECT role, content, created_at FROM ai_messages "
                + "WHERE conversation_id = ? ORDER BY id DESC LIMIT ?";
        List<MessageRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, conversationId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(0, new MessageRow(rs.getString("role"), rs.getString("content"),
                            rs.getObject("created_at", LocalDateTime.class)));
                }
            }
        }
        return result;
    }

    public static Map<String, Object> countsForHome(Connection connection, long studentId)
            throws SQLException {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("todayMinutes", 0);
        return result;
    }
}
