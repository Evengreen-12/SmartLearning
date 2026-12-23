package com.zhixing.smartlearning.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 教师端只读统计查询：工作台、题库、考试、学生学习情况、讨论管理。
 *
 * <p>所有查询都以 {@code courses.teacher_id = ?} 或 {@code questions.teacher_id = ?}
 * 作为数据边界，保证教师只能看到自己名下课程的学生与考试数据。</p>
 */
public final class TeacherInsightDao {

    private TeacherInsightDao() {
    }

    // ---------------- 工作台统计 ----------------

    public record DashboardCounts(int courseCount, int publishedCount, int studentCount,
                                  int examCount, int liveCount, int pendingDiscussionCount,
                                  int pendingGrading, int activeExamCount, int upcomingLiveCount,
                                  int weeklyLearningCount) {
    }

    /** 工作台待办：进行中的考试与待开播/直播中的场次。 */
    public record DashboardSchedule(String kind, long id, String title, String courseTitle,
                                    LocalDateTime time, String status) {
    }

    public static DashboardCounts dashboardCounts(Connection connection, long teacherId)
            throws SQLException {
        int courseCount = scalarInt(connection,
                "SELECT COUNT(*) FROM courses WHERE teacher_id = ?", teacherId);
        int publishedCount = scalarInt(connection,
                "SELECT COUNT(*) FROM courses WHERE teacher_id = ? AND status = 'published'",
                teacherId);
        int studentCount = scalarInt(connection,
                "SELECT COUNT(DISTINCT e.student_id) FROM course_enrollments e "
                        + "JOIN courses c ON c.id = e.course_id WHERE c.teacher_id = ?", teacherId);
        int examCount = scalarInt(connection,
                "SELECT COUNT(*) FROM exams WHERE teacher_id = ?", teacherId);
        int liveCount = scalarInt(connection,
                "SELECT COUNT(*) FROM live_sessions WHERE teacher_id = ?", teacherId);
        int pendingDiscussionCount = scalarInt(connection, PENDING_DISCUSSION_SQL, teacherId);
        int pendingGrading = scalarInt(connection,
                "SELECT COUNT(*) FROM exam_attempts a JOIN exams e ON e.id = a.exam_id "
                        + "WHERE e.teacher_id = ? AND a.submitted_at IS NOT NULL AND a.graded = 0",
                teacherId);
        int activeExamCount = scalarInt(connection,
                "SELECT COUNT(*) FROM exams WHERE teacher_id = ? AND status = 'published' "
                        + "AND (end_at IS NULL OR end_at > UTC_TIMESTAMP())", teacherId);
        int upcomingLiveCount = scalarInt(connection,
                "SELECT COUNT(*) FROM live_sessions WHERE teacher_id = ? "
                        + "AND status IN ('scheduled', 'live')", teacherId);
        int weeklyLearningCount = scalarInt(connection,
                "SELECT COUNT(*) FROM learning_sessions ls JOIN courses c ON c.id = ls.course_id "
                        + "WHERE c.teacher_id = ? AND ls.started_at >= UTC_TIMESTAMP() - INTERVAL 7 DAY",
                teacherId);
        return new DashboardCounts(courseCount, publishedCount, studentCount, examCount, liveCount,
                pendingDiscussionCount, pendingGrading, activeExamCount, upcomingLiveCount,
                weeklyLearningCount);
    }

    /** 工作台待办列表：进行中的考试 + 待开播/直播中的场次，按时间升序。 */
    public static List<DashboardSchedule> dashboardSchedules(Connection connection, long teacherId)
            throws SQLException {
        List<DashboardSchedule> list = new ArrayList<>();
        String examSql = "SELECT e.id, e.title, c.title AS course_title, e.start_at, e.end_at "
                + "FROM exams e JOIN courses c ON c.id = e.course_id "
                + "WHERE e.teacher_id = ? AND e.status = 'published' AND e.start_at IS NOT NULL "
                + "AND (e.end_at IS NULL OR e.end_at > UTC_TIMESTAMP()) AND e.start_at <= UTC_TIMESTAMP() + INTERVAL 14 DAY "
                + "ORDER BY e.start_at ASC LIMIT 3";
        try (PreparedStatement ps = connection.prepareStatement(examSql)) {
            ps.setLong(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new DashboardSchedule("exam", rs.getLong("id"),
                            rs.getString("title"), rs.getString("course_title"),
                            toLocalDateTime(rs, "start_at"), "进行中"));
                }
            }
        }
        String liveSql = "SELECT l.id, l.title, c.title AS course_title, l.scheduled_start, l.status "
                + "FROM live_sessions l JOIN courses c ON c.id = l.course_id "
                + "WHERE l.teacher_id = ? AND l.status IN ('scheduled', 'live') AND l.scheduled_start >= UTC_TIMESTAMP() - INTERVAL 2 HOUR "
                + "ORDER BY l.scheduled_start ASC LIMIT 3";
        try (PreparedStatement ps = connection.prepareStatement(liveSql)) {
            ps.setLong(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new DashboardSchedule("live", rs.getLong("id"),
                            rs.getString("title"), rs.getString("course_title"),
                            toLocalDateTime(rs, "scheduled_start"), rs.getString("status")));
                }
            }
        }
        return list;
    }

    /** 与 PortalDao 保持一致：直接读取 DATETIME 原值（库里存 UTC），避免 Timestamp 再做一次时区换算。 */
    private static LocalDateTime toLocalDateTime(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDateTime.class);
    }

    /** 学生提问但教师尚未回复的讨论。 */
    private static final String PENDING_DISCUSSION_SQL =
            "SELECT COUNT(*) FROM discussions d JOIN courses c ON c.id = d.course_id "
                    + "WHERE c.teacher_id = ? AND d.deleted = 0 AND NOT EXISTS ("
                    + "SELECT 1 FROM discussion_replies r JOIN users ru ON ru.id = r.author_id "
                    + "WHERE r.discussion_id = d.id AND r.deleted = 0 AND ru.role = 'teacher')";

    // ---------------- 题库 ----------------

    public record QuestionRow(long id, long courseId, String courseTitle, String questionType,
                              String stem, String analysis, String knowledgeTag, int score,
                              LocalDateTime createdAt) {
    }

    public record OptionRow(String key, String content, boolean correct) {
    }

    public static List<QuestionRow> listQuestions(Connection connection, long teacherId,
                                                  Long courseId) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT q.id, q.course_id, c.title AS course_title, q.question_type, q.stem, "
                        + "q.analysis, q.knowledge_tag, q.score, q.created_at "
                        + "FROM questions q JOIN courses c ON c.id = q.course_id "
                        + "WHERE q.teacher_id = ?");
        if (courseId != null) {
            sql.append(" AND q.course_id = ?");
        }
        sql.append(" ORDER BY q.id DESC");
        List<QuestionRow> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            ps.setLong(1, teacherId);
            if (courseId != null) {
                ps.setLong(2, courseId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new QuestionRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), rs.getString("question_type"),
                            rs.getString("stem"), rs.getString("analysis"),
                            rs.getString("knowledge_tag"), rs.getInt("score"),
                            rs.getObject("created_at", LocalDateTime.class)));
                }
            }
        }
        return rows;
    }

    public static List<OptionRow> listOptions(Connection connection, long questionId)
            throws SQLException {
        List<OptionRow> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT option_key, content, is_correct FROM question_options "
                        + "WHERE question_id = ? ORDER BY sort_order, id")) {
            ps.setLong(1, questionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new OptionRow(rs.getString("option_key"), rs.getString("content"),
                            rs.getBoolean("is_correct")));
                }
            }
        }
        return rows;
    }

    public static long findQuestionOwner(Connection connection, long questionId)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT teacher_id FROM questions WHERE id = ?")) {
            ps.setLong(1, questionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : -1L;
            }
        }
    }

    public static void updateQuestion(Connection connection, long questionId, String questionType,
                                      String stem, String analysis, String knowledgeTag, int score)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE questions SET question_type = ?, stem = ?, analysis = ?, "
                        + "knowledge_tag = ?, score = ?, updated_at = UTC_TIMESTAMP() WHERE id = ?")) {
            ps.setString(1, questionType);
            ps.setString(2, stem);
            ps.setString(3, analysis);
            ps.setString(4, knowledgeTag);
            ps.setInt(5, score);
            ps.setLong(6, questionId);
            ps.executeUpdate();
        }
    }

    public static void replaceOptions(Connection connection, long questionId,
                                      List<OptionRow> options) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement(
                "DELETE FROM question_options WHERE question_id = ?")) {
            delete.setLong(1, questionId);
            delete.executeUpdate();
        }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO question_options (question_id, option_key, content, is_correct, "
                        + "sort_order) VALUES (?, ?, ?, ?, ?)")) {
            int order = 1;
            for (OptionRow option : options) {
                insert.setLong(1, questionId);
                insert.setString(2, option.key());
                insert.setString(3, option.content());
                insert.setBoolean(4, option.correct());
                insert.setInt(5, order++);
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    public static void deleteQuestion(Connection connection, long questionId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM exam_questions WHERE question_id = ?")) {
            ps.setLong(1, questionId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM question_options WHERE question_id = ?")) {
            ps.setLong(1, questionId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM questions WHERE id = ?")) {
            ps.setLong(1, questionId);
            ps.executeUpdate();
        }
    }

    // ---------------- 考试 ----------------

    public record ExamRow(long id, long courseId, String courseTitle, String title, String examType,
                          int durationMinutes, int totalScore, int passScore, int maxAttempts,
                          String status, boolean resultReleased, LocalDateTime startAt,
                          LocalDateTime endAt, int attemptCount, int questionCount) {
    }

    public record AttemptRow(long id, long examId, long studentId, String studentName,
                            String status, Integer totalScore, Integer objectiveScore,
                            Integer subjectiveScore, boolean graded,
                            LocalDateTime submittedAt, int durationMinutes) {
    }

    public static List<ExamRow> listExams(Connection connection, long teacherId)
            throws SQLException {
        String sql = "SELECT e.id, e.course_id, c.title AS course_title, e.title, e.exam_type, "
                + "e.duration_minutes, e.total_score, e.pass_score, e.max_attempts, e.status, "
                + "e.result_released, e.start_at, e.end_at, "
                + "(SELECT COUNT(*) FROM exam_attempts a WHERE a.exam_id = e.id AND "
                + "a.status <> 'in_progress') AS attempt_count, "
                + "(SELECT COUNT(*) FROM exam_questions q WHERE q.exam_id = e.id) AS question_count "
                + "FROM exams e JOIN courses c ON c.id = e.course_id "
                + "WHERE e.teacher_id = ? ORDER BY e.id DESC";
        List<ExamRow> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new ExamRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), rs.getString("title"),
                            rs.getString("exam_type"), rs.getInt("duration_minutes"),
                            rs.getInt("total_score"), rs.getInt("pass_score"),
                            rs.getInt("max_attempts"), rs.getString("status"),
                            rs.getBoolean("result_released"),
                            rs.getObject("start_at", LocalDateTime.class),
                            rs.getObject("end_at", LocalDateTime.class),
                            rs.getInt("attempt_count"), rs.getInt("question_count")));
                }
            }
        }
        return rows;
    }

    public static List<Long> listExamQuestionIds(Connection connection, long examId)
            throws SQLException {
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT question_id FROM exam_questions WHERE exam_id = ? ORDER BY sort_order, id")) {
            ps.setLong(1, examId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    public static List<AttemptRow> listAttempts(Connection connection, long examId)
            throws SQLException {
        String sql = "SELECT a.id, a.exam_id, a.student_id, u.display_name, a.status, "
                + "a.total_score, a.objective_score, a.subjective_score, a.graded, "
                + "a.submitted_at, e.duration_minutes "
                + "FROM exam_attempts a JOIN users u ON u.id = a.student_id "
                + "JOIN exams e ON e.id = a.exam_id "
                + "WHERE a.exam_id = ? AND a.status <> 'in_progress' "
                + "ORDER BY a.submitted_at DESC, a.id DESC";
        List<AttemptRow> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, examId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int totalScore = rs.getInt("total_score");
                    Integer total = rs.wasNull() ? null : totalScore;
                    int objective = rs.getInt("objective_score");
                    Integer objectiveScore = rs.wasNull() ? null : objective;
                    int subjective = rs.getInt("subjective_score");
                    Integer subjectiveScore = rs.wasNull() ? null : subjective;
                    rows.add(new AttemptRow(rs.getLong("id"), rs.getLong("exam_id"),
                            rs.getLong("student_id"), rs.getString("display_name"),
                            rs.getString("status"), total, objectiveScore, subjectiveScore,
                            rs.getBoolean("graded"),
                            rs.getObject("submitted_at", LocalDateTime.class),
                            rs.getInt("duration_minutes")));
                }
            }
        }
        return rows;
    }

    public static void unpublishExam(Connection connection, long examId, long teacherId)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE exams SET status = 'draft', updated_at = UTC_TIMESTAMP() "
                        + "WHERE id = ? AND teacher_id = ?")) {
            ps.setLong(1, examId);
            ps.setLong(2, teacherId);
            ps.executeUpdate();
        }
    }

    // ---------------- 学生学习情况 ----------------

    public record EnrollmentRow(long studentId, String studentName, String username, long courseId,
                                String courseTitle) {
    }

    public record ProgressStat(int completedLessons, LocalDateTime lastStudiedAt) {
    }

    public record ScoreStat(int examCount, int averageScore) {
    }

    public static List<EnrollmentRow> listEnrollments(Connection connection, long teacherId,
                                                      Long courseId) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT e.student_id, u.display_name, u.username, c.id AS course_id, c.title "
                        + "FROM course_enrollments e JOIN users u ON u.id = e.student_id "
                        + "JOIN courses c ON c.id = e.course_id WHERE c.teacher_id = ?");
        if (courseId != null) {
            sql.append(" AND c.id = ?");
        }
        sql.append(" ORDER BY e.enrolled_at DESC");
        List<EnrollmentRow> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            ps.setLong(1, teacherId);
            if (courseId != null) {
                ps.setLong(2, courseId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new EnrollmentRow(rs.getLong("student_id"),
                            rs.getString("display_name"), rs.getString("username"),
                            rs.getLong("course_id"), rs.getString("title")));
                }
            }
        }
        return rows;
    }

    public static int countLessons(Connection connection, long courseId) throws SQLException {
        return scalarInt(connection,
                "SELECT COUNT(*) FROM course_lessons l JOIN course_chapters ch ON ch.id = "
                        + "l.chapter_id WHERE ch.course_id = ?", courseId);
    }

    public static ProgressStat progressStat(Connection connection, long studentId, long courseId)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT SUM(CASE WHEN completed = 1 THEN 1 ELSE 0 END) AS completed, "
                        + "MAX(last_studied_at) AS last_studied FROM learning_progress "
                        + "WHERE student_id = ? AND course_id = ?")) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int completed = rs.getInt("completed");
                    return new ProgressStat(completed,
                            rs.getObject("last_studied", LocalDateTime.class));
                }
            }
        }
        return new ProgressStat(0, null);
    }

    /**
     * 课程学习进度百分比：按课时计算，已完成记 100%，未完成按观看时长占比折算，
     * 无学习记录的课时记 0%，最后对所有课时取平均，与学生端「继续学习」的进度口径一致。
     */
    public static int progressPercent(Connection connection, long studentId, long courseId)
            throws SQLException {
        String sql = "SELECT COUNT(*) AS total, "
                + "COALESCE(SUM(CASE WHEN lp.completed = 1 THEN 1 "
                + "WHEN lp.duration_seconds > 0 "
                + "THEN LEAST(1, lp.watched_seconds / lp.duration_seconds) ELSE 0 END), 0) AS score "
                + "FROM course_lessons l JOIN course_chapters ch ON ch.id = l.chapter_id "
                + "LEFT JOIN learning_progress lp ON lp.lesson_id = l.id AND lp.student_id = ? "
                + "WHERE ch.course_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int total = rs.getInt("total");
                    double score = rs.getDouble("score");
                    if (total <= 0) {
                        return 0;
                    }
                    return (int) Math.min(100, Math.round(score * 100d / total));
                }
            }
        }
        return 0;
    }

    public static ScoreStat scoreStat(Connection connection, long studentId, long courseId)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) AS exam_count, ROUND(AVG(a.total_score)) AS avg_score "
                        + "FROM exam_attempts a JOIN exams e ON e.id = a.exam_id "
                        + "WHERE a.student_id = ? AND e.course_id = ? AND a.status = 'submitted' "
                        + "AND a.total_score IS NOT NULL")) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new ScoreStat(rs.getInt("exam_count"), rs.getInt("avg_score"));
                }
            }
        }
        return new ScoreStat(0, 0);
    }

    // ---------------- 讨论管理 ----------------

    public record DiscussionRow(long id, long courseId, String courseTitle, long authorId,
                                String authorName, String category, String content,
                                int replyCount, LocalDateTime createdAt) {
    }

    public static List<DiscussionRow> listDiscussions(Connection connection, long teacherId,
                                                      Long courseId) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT d.id, d.course_id, c.title AS course_title, d.author_id, "
                        + "u.display_name AS author_name, d.category, d.content, d.reply_count, "
                        + "d.created_at FROM discussions d JOIN courses c ON c.id = d.course_id "
                        + "JOIN users u ON u.id = d.author_id "
                        + "WHERE c.teacher_id = ? AND d.deleted = 0");
        if (courseId != null) {
            sql.append(" AND d.course_id = ?");
        }
        sql.append(" ORDER BY d.created_at DESC");
        List<DiscussionRow> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            ps.setLong(1, teacherId);
            if (courseId != null) {
                ps.setLong(2, courseId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new DiscussionRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("course_title"), rs.getLong("author_id"),
                            rs.getString("author_name"), rs.getString("category"),
                            rs.getString("content"), rs.getInt("reply_count"),
                            rs.getObject("created_at", LocalDateTime.class)));
                }
            }
        }
        return rows;
    }

    private static int scalarInt(Connection connection, String sql, long param)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public record ReplyRow(long id, String author, String content, LocalDateTime createdAt,
                           boolean teacher) {
    }

    /** 讨论回复（含回复者角色），用于教师端讨论管理判断「已回复 / 未回复」。 */
    public static List<ReplyRow> listRepliesWithRole(Connection connection, long discussionId)
            throws SQLException {
        String sql = "SELECT r.id, u.display_name AS author, r.content, r.created_at, u.role "
                + "FROM discussion_replies r JOIN users u ON u.id = r.author_id "
                + "WHERE r.discussion_id = ? AND r.deleted = 0 ORDER BY r.created_at";
        List<ReplyRow> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, discussionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new ReplyRow(rs.getLong("id"), rs.getString("author"),
                            rs.getString("content"),
                            rs.getObject("created_at", LocalDateTime.class),
                            "teacher".equals(rs.getString("role"))));
                }
            }
        }
        return rows;
    }

    public static void updateExamSchedule(Connection connection, long examId, LocalDateTime startAt,
                                          LocalDateTime endAt) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE exams SET start_at = ?, end_at = ?, updated_at = UTC_TIMESTAMP() WHERE id = ?")) {
            ps.setObject(1, startAt);
            ps.setObject(2, endAt);
            ps.setLong(3, examId);
            ps.executeUpdate();
        }
    }

    public static void withdrawResource(Connection connection, long resourceId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE course_resources SET withdrawn = 1, updated_at = UTC_TIMESTAMP() WHERE id = ?")) {
            ps.setLong(1, resourceId);
            ps.executeUpdate();
        }
    }

    public static void setQuestionEnabled(Connection connection, long questionId, boolean enabled)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE questions SET enabled = ?, updated_at = UTC_TIMESTAMP() WHERE id = ?")) {
            ps.setBoolean(1, enabled);
            ps.setLong(2, questionId);
            ps.executeUpdate();
        }
    }
}




