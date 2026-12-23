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
import java.util.List;

/**
 * 课程讨论、回复、点赞与公告的 JDBC 数据访问，包含课程成员权限检查。
 */
public final class DiscussionDao {

    private DiscussionDao() {
    }

    public record DiscussionRow(long id, long courseId, long authorId, String authorName,
                                String authorAvatar, String category, String content,
                                int replyCount, int likeCount, LocalDateTime createdAt,
                                boolean liked) {
    }

    public record ReplyRow(long id, long discussionId, long authorId, String authorName,
                           String authorAvatar, String content, int likeCount,
                           LocalDateTime createdAt) {
    }

    public record AnnouncementRow(long id, String title, String content, LocalDateTime publishedAt,
                                  Long courseId, String courseTitle) {
    }

    /** 课程成员：已订阅的学生，或该课程的负责教师。 */
    public static boolean isCourseMember(Connection connection, long courseId, long userId,
                                         String role) throws SQLException {
        if ("teacher".equals(role)) {
            String sql = "SELECT 1 FROM courses WHERE id = ? AND teacher_id = ?";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setLong(1, courseId);
                ps.setLong(2, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        }
        String sql = "SELECT 1 FROM course_enrollments WHERE course_id = ? AND student_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public static void requireCourseMember(Connection connection, long courseId, long userId,
                                           String role) throws SQLException {
        if (!isCourseMember(connection, courseId, userId, role)) {
            throw ApiException.notEnrolled();
        }
    }

    private static DiscussionRow mapDiscussion(ResultSet rs, long viewerId, boolean withLiked)
            throws SQLException {
        long id = rs.getLong("id");
        boolean liked = withLiked && rs.getBoolean("liked");
        return new DiscussionRow(id, rs.getLong("course_id"), rs.getLong("author_id"),
                rs.getString("author_name"), rs.getString("author_avatar"),
                rs.getString("category"), rs.getString("content"), rs.getInt("reply_count"),
                rs.getInt("like_count"), rs.getObject("created_at", LocalDateTime.class), liked);
    }

    public static List<DiscussionRow> listDiscussions(Connection connection, long courseId,
                                                      long viewerId, String category,
                                                      String keyword, boolean hot)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT d.id, d.course_id, d.author_id, u.display_name AS author_name, "
                        + "u.avatar_url AS author_avatar, d.category, d.content, d.reply_count, "
                        + "d.like_count, d.created_at, "
                        + "CASE WHEN dl.id IS NULL THEN FALSE ELSE TRUE END AS liked "
                        + "FROM discussions d JOIN users u ON u.id = d.author_id "
                        + "LEFT JOIN discussion_likes dl ON dl.discussion_id = d.id "
                        + "AND dl.user_id = ? "
                        + "WHERE d.course_id = ? AND d.deleted = FALSE ");
        List<Object> params = new ArrayList<>();
        params.add(viewerId);
        params.add(courseId);
        if (category != null && !category.isBlank() && !"全部".equals(category)) {
            sql.append("AND d.category = ? ");
            params.add(category);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append("AND d.content LIKE ? ");
            params.add("%" + keyword.trim() + "%");
        }
        sql.append(hot ? "ORDER BY (d.like_count + d.reply_count) DESC, d.created_at DESC "
                : "ORDER BY d.created_at DESC");
        List<DiscussionRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapDiscussion(rs, viewerId, true));
                }
            }
        }
        return result;
    }

    public static DiscussionRow findDiscussion(Connection connection, long discussionId,
                                               long viewerId) throws SQLException {
        String sql = "SELECT d.id, d.course_id, d.author_id, u.display_name AS author_name, "
                + "u.avatar_url AS author_avatar, d.category, d.content, d.reply_count, "
                + "d.like_count, d.created_at, "
                + "CASE WHEN dl.id IS NULL THEN FALSE ELSE TRUE END AS liked "
                + "FROM discussions d JOIN users u ON u.id = d.author_id "
                + "LEFT JOIN discussion_likes dl ON dl.discussion_id = d.id AND dl.user_id = ? "
                + "WHERE d.id = ? AND d.deleted = FALSE";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, viewerId);
            ps.setLong(2, discussionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDiscussion(rs, viewerId, true) : null;
            }
        }
    }

    public static long createDiscussion(Connection connection, long courseId, long authorId,
                                        String category, String content) throws SQLException {
        String sql = "INSERT INTO discussions (course_id, author_id, category, content, reply_count, "
                + "like_count, deleted, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, 0, 0, FALSE, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, courseId);
            ps.setLong(2, authorId);
            ps.setString(3, category);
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

    public static void softDeleteDiscussion(Connection connection, long discussionId, long userId,
                                            boolean teacher) throws SQLException {
        String sql = teacher
                ? "UPDATE discussions d JOIN courses c ON c.id = d.course_id "
                + "SET d.deleted = TRUE, d.updated_at = ? "
                + "WHERE d.id = ? AND c.teacher_id = ?"
                : "UPDATE discussions SET deleted = TRUE, updated_at = ? WHERE id = ? AND author_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, TimeUtil.utcNow());
            ps.setLong(2, discussionId);
            ps.setLong(3, userId);
            if (ps.executeUpdate() == 0) {
                throw ApiException.forbidden();
            }
        }
    }

    public static List<ReplyRow> listReplies(Connection connection, long discussionId)
            throws SQLException {
        String sql = "SELECT r.id, r.discussion_id, r.author_id, u.display_name AS author_name, "
                + "u.avatar_url AS author_avatar, r.content, r.like_count, r.created_at "
                + "FROM discussion_replies r JOIN users u ON u.id = r.author_id "
                + "WHERE r.discussion_id = ? AND r.deleted = FALSE ORDER BY r.created_at";
        List<ReplyRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, discussionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new ReplyRow(rs.getLong("id"), rs.getLong("discussion_id"),
                            rs.getLong("author_id"), rs.getString("author_name"),
                            rs.getString("author_avatar"), rs.getString("content"),
                            rs.getInt("like_count"),
                            rs.getObject("created_at", LocalDateTime.class)));
                }
            }
        }
        return result;
    }

    public static long createReply(Connection connection, long discussionId, long authorId,
                                   String content) throws SQLException {
        String sql = "INSERT INTO discussion_replies (discussion_id, author_id, content, like_count, "
                + "deleted, created_at) VALUES (?, ?, ?, 0, FALSE, ?)";
        long replyId;
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, discussionId);
            ps.setLong(2, authorId);
            ps.setString(3, content);
            ps.setObject(4, TimeUtil.utcNow());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                replyId = keys.getLong(1);
            }
        }
        String update = "UPDATE discussions SET reply_count = "
                + "(SELECT COUNT(*) FROM discussion_replies r WHERE r.discussion_id = ? "
                + "AND r.deleted = FALSE), updated_at = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(update)) {
            ps.setLong(1, discussionId);
            ps.setObject(2, TimeUtil.utcNow());
            ps.setLong(3, discussionId);
            ps.executeUpdate();
        }
        return replyId;
    }

    public static void softDeleteReply(Connection connection, long replyId, long userId,
                                       boolean teacher) throws SQLException {
        long discussionId;
        String find = "SELECT discussion_id FROM discussion_replies WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(find)) {
            ps.setLong(1, replyId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw ApiException.notFound();
                }
                discussionId = rs.getLong(1);
            }
        }
        String sql = teacher
                ? "UPDATE discussion_replies r JOIN discussions d ON d.id = r.discussion_id "
                + "JOIN courses c ON c.id = d.course_id SET r.deleted = TRUE "
                + "WHERE r.id = ? AND c.teacher_id = ?"
                : "UPDATE discussion_replies SET deleted = TRUE WHERE id = ? AND author_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, replyId);
            ps.setLong(2, userId);
            if (ps.executeUpdate() == 0) {
                throw ApiException.forbidden();
            }
        }
        String update = "UPDATE discussions SET reply_count = "
                + "(SELECT COUNT(*) FROM discussion_replies r WHERE r.discussion_id = ? "
                + "AND r.deleted = FALSE), updated_at = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(update)) {
            ps.setLong(1, discussionId);
            ps.setObject(2, TimeUtil.utcNow());
            ps.setLong(3, discussionId);
            ps.executeUpdate();
        }
    }

    public record LikeResult(int likeCount, boolean liked) {
    }

    public static LikeResult toggleLike(Connection connection, long discussionId, long userId)
            throws SQLException {
        String exists = "SELECT 1 FROM discussion_likes WHERE discussion_id = ? AND user_id = ?";
        boolean liked;
        try (PreparedStatement ps = connection.prepareStatement(exists)) {
            ps.setLong(1, discussionId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                liked = rs.next();
            }
        }
        if (liked) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM discussion_likes WHERE discussion_id = ? AND user_id = ?")) {
                ps.setLong(1, discussionId);
                ps.setLong(2, userId);
                ps.executeUpdate();
            }
        } else {
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO discussion_likes (discussion_id, user_id, created_at) "
                            + "VALUES (?, ?, ?)")) {
                ps.setLong(1, discussionId);
                ps.setLong(2, userId);
                ps.setObject(3, TimeUtil.utcNow());
                ps.executeUpdate();
            }
        }
        int count = likeCount(connection, discussionId);
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE discussions SET like_count = ?, updated_at = ? WHERE id = ?")) {
            ps.setInt(1, count);
            ps.setObject(2, TimeUtil.utcNow());
            ps.setLong(3, discussionId);
            ps.executeUpdate();
        }
        return new LikeResult(count, !liked);
    }

    public static int likeCount(Connection connection, long discussionId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM discussion_likes WHERE discussion_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, discussionId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    // ------------------------------------------------------------------
    // 公告
    // ------------------------------------------------------------------
    public static List<AnnouncementRow> listAnnouncements(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT a.id, a.title, a.content, a.published_at, a.course_id, "
                + "c.title AS course_title FROM announcements a "
                + "LEFT JOIN courses c ON c.id = a.course_id "
                + "WHERE a.course_id IS NULL OR a.course_id IN "
                + "(SELECT course_id FROM course_enrollments WHERE student_id = ?) "
                + "ORDER BY a.published_at DESC LIMIT 50";
        List<AnnouncementRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new AnnouncementRow(rs.getLong("id"), rs.getString("title"),
                            rs.getString("content"),
                            rs.getObject("published_at", LocalDateTime.class),
                            (Long) rs.getObject("course_id"), rs.getString("course_title")));
                }
            }
        }
        return result;
    }

    public static AnnouncementRow findAnnouncement(Connection connection, long announcementId,
                                                   long studentId) throws SQLException {
        for (AnnouncementRow row : listAnnouncements(connection, studentId)) {
            if (row.id() == announcementId) {
                return row;
            }
        }
        return null;
    }

    public static List<AnnouncementRow> listAllAnnouncements(Connection connection)
            throws SQLException {
        String sql = "SELECT a.id, a.title, a.content, a.published_at, a.course_id, "
                + "c.title AS course_title FROM announcements a "
                + "LEFT JOIN courses c ON c.id = a.course_id "
                + "ORDER BY a.published_at DESC LIMIT 50";
        List<AnnouncementRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new AnnouncementRow(rs.getLong("id"), rs.getString("title"),
                        rs.getString("content"),
                        rs.getObject("published_at", LocalDateTime.class),
                        (Long) rs.getObject("course_id"), rs.getString("course_title")));
            }
        }
        return result;
    }

    public static long createAnnouncement(Connection connection, Long courseId, long authorId,
                                          String title, String content) throws SQLException {
        String sql = "INSERT INTO announcements (course_id, author_id, title, content, published_at, "
                + "created_at) VALUES (?, ?, ?, ?, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            if (courseId == null) {
                ps.setNull(1, java.sql.Types.BIGINT);
            } else {
                ps.setLong(1, courseId);
            }
            ps.setLong(2, authorId);
            ps.setString(3, title);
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

    /** 教师端公告管理：只返回该教师本人发布的公告（含未关联课程的全站公告）。 */
    public static List<AnnouncementRow> listTeacherAnnouncements(Connection connection,
                                                                 long teacherId)
            throws SQLException {
        String sql = "SELECT a.id, a.title, a.content, a.published_at, a.course_id, "
                + "c.title AS course_title FROM announcements a "
                + "LEFT JOIN courses c ON c.id = a.course_id "
                + "WHERE a.author_id = ? ORDER BY a.published_at DESC LIMIT 100";
        List<AnnouncementRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new AnnouncementRow(rs.getLong("id"), rs.getString("title"),
                            rs.getString("content"),
                            rs.getObject("published_at", LocalDateTime.class),
                            (Long) rs.getObject("course_id"), rs.getString("course_title")));
                }
            }
        }
        return result;
    }

    /** 公告作者校验：只有作者本人可以编辑或删除。 */
    public static Long findAnnouncementAuthor(Connection connection, long announcementId)
            throws SQLException {
        String sql = "SELECT author_id FROM announcements WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, announcementId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("author_id") : null;
            }
        }
    }

    public static void updateAnnouncement(Connection connection, long announcementId,
                                          Long courseId, String title, String content)
            throws SQLException {
        String sql = "UPDATE announcements SET course_id = ?, title = ?, content = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            if (courseId == null) {
                ps.setNull(1, java.sql.Types.BIGINT);
            } else {
                ps.setLong(1, courseId);
            }
            ps.setString(2, title);
            ps.setString(3, content);
            ps.setLong(4, announcementId);
            ps.executeUpdate();
        }
    }

    public static void deleteAnnouncement(Connection connection, long announcementId)
            throws SQLException {
        String sql = "DELETE FROM announcements WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, announcementId);
            ps.executeUpdate();
        }
    }
}
