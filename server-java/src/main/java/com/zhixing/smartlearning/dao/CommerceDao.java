package com.zhixing.smartlearning.dao;

import com.zhixing.smartlearning.dto.business.CommerceDtos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * 课程电商化（订阅 / 订单 / 评价）与社区种草笔记 DAO。
 *
 * <p>权限约定：course_enrollments 表示「拥有观看权限」（免费订阅成功 / 付费购买成功），
 * course_subscribe 表示「订阅关注」（免费订阅即拥有权限；付费订阅仅关注，还需购买）。</p>
 */
public final class CommerceDao {

    private CommerceDao() {
    }

    // ------------------------------------------------------------------
    // 订阅关注
    // ------------------------------------------------------------------

    public static String findStudentName(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT display_name FROM users WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : "";
            }
        }
    }

    public static boolean subscribe(Connection connection, long studentId, long courseId)
            throws SQLException {
        String sql = "INSERT IGNORE INTO course_subscribe (student_id, course_id) VALUES (?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            return ps.executeUpdate() > 0;
        }
    }

    public static boolean unsubscribe(Connection connection, long studentId, long courseId)
            throws SQLException {
        String sql = "DELETE FROM course_subscribe WHERE student_id = ? AND course_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            return ps.executeUpdate() > 0;
        }
    }

    public static boolean isSubscribed(Connection connection, long studentId, long courseId)
            throws SQLException {
        String sql = "SELECT 1 FROM course_subscribe WHERE student_id = ? AND course_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // ------------------------------------------------------------------
    // 订单
    // ------------------------------------------------------------------

    public static long createOrder(Connection connection, long studentId, long courseId,
                                   java.math.BigDecimal price, String orderNo) throws SQLException {
        String sql = "INSERT INTO course_order (order_no, student_id, course_id, price, "
                + "order_status) VALUES (?, ?, ?, ?, 'pending')";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, orderNo);
            ps.setLong(2, studentId);
            ps.setLong(3, courseId);
            ps.setBigDecimal(4, price);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /** 支付成功：订单状态置为已完成，记录支付时间。 */
    public static boolean payOrder(Connection connection, long studentId, String orderNo)
            throws SQLException {
        String sql = "UPDATE course_order SET order_status = 'completed', "
                + "paid_time = UTC_TIMESTAMP() WHERE order_no = ? AND student_id = ? "
                + "AND order_status = 'pending'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, orderNo);
            ps.setLong(2, studentId);
            return ps.executeUpdate() > 0;
        }
    }

    public record OrderRow(long id, String orderNo, long courseId, String courseTitle,
                           String coverImg, java.math.BigDecimal price, String orderStatus,
                           java.time.LocalDateTime orderTime) {
    }

    public static List<OrderRow> listOrders(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT o.id, o.order_no, o.course_id, c.title AS course_title, "
                + "COALESCE(c.cover_img, c.cover_url) AS cover_img, o.price, o.order_status, "
                + "o.order_time FROM course_order o JOIN courses c ON c.id = o.course_id "
                + "WHERE o.student_id = ? ORDER BY o.id DESC";
        List<OrderRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("order_time");
                    result.add(new OrderRow(rs.getLong("id"), rs.getString("order_no"),
                            rs.getLong("course_id"), rs.getString("course_title"),
                            rs.getString("cover_img"), rs.getBigDecimal("price"),
                            rs.getString("order_status"),
                            ts == null ? null : ts.toLocalDateTime()));
                }
            }
        }
        return result;
    }

    // ------------------------------------------------------------------
    // 评价
    // ------------------------------------------------------------------

    public static void insertReview(Connection connection, long studentId, long courseId,
                                    int starScore, String content, String imgUrl)
            throws SQLException {
        String sql = "INSERT INTO course_review (student_id, course_id, star_score, content, "
                + "img_url) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            ps.setInt(3, starScore);
            ps.setString(4, content);
            ps.setString(5, imgUrl);
            ps.executeUpdate();
        }
    }

    public record ReviewRow(long id, String studentName, int starScore, String content,
                            String imgUrl, java.time.LocalDateTime createTime) {
    }

    public static List<ReviewRow> listReviews(Connection connection, long courseId)
            throws SQLException {
        String sql = "SELECT r.id, u.display_name AS student_name, r.star_score, r.content, "
                + "r.img_url, r.create_time FROM course_review r "
                + "JOIN users u ON u.id = r.student_id WHERE r.course_id = ? ORDER BY r.id DESC";
        List<ReviewRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("create_time");
                    result.add(new ReviewRow(rs.getLong("id"), rs.getString("student_name"),
                            rs.getInt("star_score"), rs.getString("content"),
                            rs.getString("img_url"),
                            ts == null ? null : ts.toLocalDateTime()));
                }
            }
        }
        return result;
    }

    // ------------------------------------------------------------------
    // 种草笔记
    // ------------------------------------------------------------------

    public static long insertNote(Connection connection, long studentId, Long courseId,
                                  String content, String imgUrl) throws SQLException {
        String sql = "INSERT INTO study_note (student_id, course_id, content, img_url) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, studentId);
            if (courseId == null) {
                ps.setNull(2, java.sql.Types.BIGINT);
            } else {
                ps.setLong(2, courseId);
            }
            ps.setString(3, content);
            ps.setString(4, imgUrl);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public record NoteRow(long id, long studentId, String studentName, Long courseId,
                          String courseTitle, String content, String imgUrl, int likeCount,
                          java.time.LocalDateTime createTime) {
    }

    private static final String NOTE_COLUMNS =
            "n.id, n.student_id, u.display_name AS student_name, n.course_id, "
                    + "c.title AS course_title, n.content, n.img_url, n.like_count, n.create_time ";

    public static NoteRow findNote(Connection connection, long noteId) throws SQLException {
        String sql = "SELECT " + NOTE_COLUMNS + "FROM study_note n "
                + "JOIN users u ON u.id = n.student_id "
                + "LEFT JOIN courses c ON c.id = n.course_id WHERE n.id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, noteId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapNote(rs) : null;
            }
        }
    }

    public static List<NoteRow> listNotes(Connection connection, int limit) throws SQLException {
        String sql = "SELECT " + NOTE_COLUMNS + "FROM study_note n "
                + "JOIN users u ON u.id = n.student_id "
                + "LEFT JOIN courses c ON c.id = n.course_id "
                + "ORDER BY n.like_count DESC, n.id DESC LIMIT ?";
        List<NoteRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapNote(rs));
                }
            }
        }
        return result;
    }

    private static NoteRow mapNote(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("create_time");
        long courseId = rs.getLong("course_id");
        return new NoteRow(rs.getLong("id"), rs.getLong("student_id"),
                rs.getString("student_name"), rs.wasNull() ? null : courseId,
                rs.getString("course_title"), rs.getString("content"), rs.getString("img_url"),
                rs.getInt("like_count"), ts == null ? null : ts.toLocalDateTime());
    }

    public static boolean isLiked(Connection connection, long studentId, long noteId)
            throws SQLException {
        String sql = "SELECT 1 FROM note_like WHERE student_id = ? AND note_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, noteId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public static boolean likeNote(Connection connection, long studentId, long noteId)
            throws SQLException {
        String sql = "INSERT IGNORE INTO note_like (student_id, note_id) VALUES (?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, noteId);
            if (ps.executeUpdate() > 0) {
                incrementLike(connection, noteId, 1);
                return true;
            }
            return false;
        }
    }

    public static boolean unlikeNote(Connection connection, long studentId, long noteId)
            throws SQLException {
        String sql = "DELETE FROM note_like WHERE student_id = ? AND note_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, noteId);
            if (ps.executeUpdate() > 0) {
                incrementLike(connection, noteId, -1);
                return true;
            }
            return false;
        }
    }

    private static void incrementLike(Connection connection, long noteId, int delta)
            throws SQLException {
        String sql = "UPDATE study_note SET like_count = GREATEST(0, like_count + ?) WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, delta);
            ps.setLong(2, noteId);
            ps.executeUpdate();
        }
    }

    public record CommentRow(long id, String studentName, String content, String imgUrl,
                             java.time.LocalDateTime createTime) {
    }

    public static void insertComment(Connection connection, long studentId, long noteId,
                                     String content, String imgUrl) throws SQLException {
        String sql = "INSERT INTO note_comment (student_id, note_id, content, img_url) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, noteId);
            ps.setString(3, content);
            ps.setString(4, imgUrl);
            ps.executeUpdate();
        }
    }

    public static List<CommentRow> listComments(Connection connection, long noteId)
            throws SQLException {
        String sql = "SELECT c.id, u.display_name AS student_name, c.content, c.img_url, "
                + "c.create_time FROM note_comment c JOIN users u ON u.id = c.student_id "
                + "WHERE c.note_id = ? ORDER BY c.id";
        List<CommentRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, noteId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("create_time");
                    result.add(new CommentRow(rs.getLong("id"), rs.getString("student_name"),
                            rs.getString("content"), rs.getString("img_url"),
                            ts == null ? null : ts.toLocalDateTime()));
                }
            }
        }
        return result;
    }
}


