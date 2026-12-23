package com.zhixing.smartlearning.dao;

import com.zhixing.smartlearning.util.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 课堂签到数据访问：场次、签到记录与统计。 */
public final class CheckinDao {

    private CheckinDao() {
    }

    /** 签到场次行（含课程名、应到人数与已签人数）。 */
    public record SessionRow(long id, long courseId, String courseTitle, long teacherId,
                             String title, LocalDateTime startAt, LocalDateTime endAt,
                             int totalStudents, int checkedCount) {
        public boolean active(LocalDateTime now) {
            return !now.isBefore(startAt) && !now.isAfter(endAt);
        }
    }

    /** 签到记录行。 */
    public record RecordRow(long studentId, String studentName, String username,
                            LocalDateTime checkedAt) {
    }

    public static long createSession(Connection connection, long courseId, long teacherId,
                                     String title, LocalDateTime startAt, LocalDateTime endAt)
            throws SQLException {
        String sql = "INSERT INTO checkin_sessions (course_id, teacher_id, title, start_at, end_at, "
                + "created_at) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, courseId);
            ps.setLong(2, teacherId);
            ps.setString(3, title);
            ps.setObject(4, startAt);
            ps.setObject(5, endAt);
            ps.setObject(6, TimeUtil.utcNow());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    /** 教师端：某教师（可按课程过滤）的全部签到场次，按开始时间倒序。 */
    public static List<SessionRow> listByTeacher(Connection connection, long teacherId,
                                                 Long courseId) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT s.id, s.course_id, c.title AS course_title, s.teacher_id, s.title, "
                        + "s.start_at, s.end_at, "
                        + "(SELECT COUNT(*) FROM course_enrollments e WHERE e.course_id = s.course_id) "
                        + "AS total_students, "
                        + "(SELECT COUNT(*) FROM checkin_records r WHERE r.session_id = s.id) "
                        + "AS checked_count "
                        + "FROM checkin_sessions s JOIN courses c ON c.id = s.course_id "
                        + "WHERE s.teacher_id = ? ");
        if (courseId != null) {
            sql.append("AND s.course_id = ? ");
        }
        sql.append("ORDER BY s.start_at DESC, s.id DESC LIMIT 100");
        List<SessionRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            ps.setLong(1, teacherId);
            if (courseId != null) {
                ps.setLong(2, courseId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new SessionRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), rs.getLong("teacher_id"),
                            rs.getString("title"),
                            rs.getObject("start_at", LocalDateTime.class),
                            rs.getObject("end_at", LocalDateTime.class),
                            rs.getInt("total_students"), rs.getInt("checked_count")));
                }
            }
        }
        return result;
    }

    public static SessionRow findSession(Connection connection, long sessionId)
            throws SQLException {
        String sql = "SELECT s.id, s.course_id, c.title AS course_title, s.teacher_id, s.title, "
                + "s.start_at, s.end_at, "
                + "(SELECT COUNT(*) FROM course_enrollments e WHERE e.course_id = s.course_id) "
                + "AS total_students, "
                + "(SELECT COUNT(*) FROM checkin_records r WHERE r.session_id = s.id) "
                + "AS checked_count "
                + "FROM checkin_sessions s JOIN courses c ON c.id = s.course_id WHERE s.id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new SessionRow(rs.getLong("id"), rs.getLong("course_id"),
                        rs.getString("course_title"), rs.getLong("teacher_id"),
                        rs.getString("title"),
                        rs.getObject("start_at", LocalDateTime.class),
                        rs.getObject("end_at", LocalDateTime.class),
                        rs.getInt("total_students"), rs.getInt("checked_count"));
            }
        }
    }

    public static List<RecordRow> listRecords(Connection connection, long sessionId)
            throws SQLException {
        String sql = "SELECT u.id, u.display_name, u.username, r.checked_at "
                + "FROM checkin_records r JOIN users u ON u.id = r.student_id "
                + "WHERE r.session_id = ? ORDER BY r.checked_at";
        List<RecordRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new RecordRow(rs.getLong("id"), rs.getString("display_name"),
                            rs.getString("username"),
                            rs.getObject("checked_at", LocalDateTime.class)));
                }
            }
        }
        return result;
    }

    public static void deleteSession(Connection connection, long sessionId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM checkin_sessions WHERE id = ?")) {
            ps.setLong(1, sessionId);
            ps.executeUpdate();
        }
    }

    /** 学生端：本人所选课程的全部签到场次，并标记是否已签到。 */
    public static List<SessionRow> listForStudent(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT s.id, s.course_id, c.title AS course_title, s.teacher_id, s.title, "
                + "s.start_at, s.end_at, "
                + "(SELECT COUNT(*) FROM course_enrollments e WHERE e.course_id = s.course_id) "
                + "AS total_students, "
                + "(SELECT COUNT(*) FROM checkin_records r WHERE r.session_id = s.id) "
                + "AS checked_count "
                + "FROM checkin_sessions s JOIN courses c ON c.id = s.course_id "
                + "WHERE s.course_id IN (SELECT course_id FROM course_enrollments WHERE student_id = ?) "
                + "ORDER BY s.start_at DESC, s.id DESC LIMIT 100";
        List<SessionRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new SessionRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), rs.getLong("teacher_id"),
                            rs.getString("title"),
                            rs.getObject("start_at", LocalDateTime.class),
                            rs.getObject("end_at", LocalDateTime.class),
                            rs.getInt("total_students"), rs.getInt("checked_count")));
                }
            }
        }
        return result;
    }

    /** 学生是否已签到，返回签到时间；未签到返回 null。 */
    public static LocalDateTime findCheckinTime(Connection connection, long sessionId,
                                                long studentId) throws SQLException {
        String sql = "SELECT checked_at FROM checkin_records WHERE session_id = ? AND student_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, sessionId);
            ps.setLong(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getObject("checked_at", LocalDateTime.class) : null;
            }
        }
    }

    public static boolean isEnrolled(Connection connection, long courseId, long studentId)
            throws SQLException {
        String sql = "SELECT 1 FROM course_enrollments WHERE course_id = ? AND student_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            ps.setLong(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 写入签到记录；已签到时不重复插入（唯一索引兜底）。 */
    public static boolean checkin(Connection connection, long sessionId, long studentId,
                                  LocalDateTime checkedAt) throws SQLException {
        String sql = "INSERT IGNORE INTO checkin_records (session_id, student_id, checked_at) "
                + "VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, sessionId);
            ps.setLong(2, studentId);
            ps.setObject(3, checkedAt);
            return ps.executeUpdate() > 0;
        }
    }
}
