package com.zhixing.smartlearning.dao;

import com.zhixing.smartlearning.util.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 考试、题目、答卷、答案与成绩的 JDBC 数据访问。
 */
public final class ExamDao {

    private ExamDao() {
    }

    public record ExamRow(long id, long courseId, long teacherId, String title, String description,
                          String examType, int durationMinutes, int totalScore, int passScore,
                          int maxAttempts, String status, boolean resultReleased,
                          LocalDateTime startAt, LocalDateTime endAt, String courseTitle,
                          int questionCount) {
    }

    public record ExamListRow(ExamRow exam, int attemptsUsed, Integer lastScore, boolean inProgress) {
    }

    public record OptionRow(String key, String content, boolean correct) {
    }

    public record QuestionRow(long id, String type, String stem, String analysis,
                              String knowledgeTag, int score, List<OptionRow> options) {
    }

    public record AttemptRow(long id, long examId, long studentId, int attemptNo, String status,
                             LocalDateTime startedAt, LocalDateTime deadlineAt,
                             LocalDateTime submittedAt, int objectiveScore,
                             Integer subjectiveScore, Integer totalScore, boolean graded) {
    }

    public record AnswerRow(long id, long attemptId, long questionId, String answerText,
                            Boolean correct, Integer score, boolean graded,
                            LocalDateTime answeredAt) {
    }

    private static final String EXAM_COLUMNS =
            "e.id, e.course_id, e.teacher_id, e.title, e.description, e.exam_type, "
                    + "e.duration_minutes, e.total_score, e.pass_score, e.max_attempts, e.status, "
                    + "e.result_released, e.start_at, e.end_at, c.title AS course_title, "
                    + "(SELECT COUNT(*) FROM exam_questions eq WHERE eq.exam_id = e.id) AS question_count "
                    + "FROM exams e JOIN courses c ON c.id = e.course_id ";

    private static ExamRow mapExam(ResultSet rs) throws SQLException {
        return new ExamRow(rs.getLong("id"), rs.getLong("course_id"), rs.getLong("teacher_id"),
                rs.getString("title"), rs.getString("description"), rs.getString("exam_type"),
                rs.getInt("duration_minutes"), rs.getInt("total_score"), rs.getInt("pass_score"),
                rs.getInt("max_attempts"), rs.getString("status"), rs.getBoolean("result_released"),
                rs.getObject("start_at", LocalDateTime.class),
                rs.getObject("end_at", LocalDateTime.class),
                rs.getString("course_title"), rs.getInt("question_count"));
    }

    // ------------------------------------------------------------------
    // 学生端查询
    // ------------------------------------------------------------------
    public static List<ExamListRow> listExamsForStudent(Connection connection, long studentId,
                                                        Long courseId) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT ").append(EXAM_COLUMNS)
                .append("JOIN course_enrollments en ON en.course_id = e.course_id "
                        + "AND en.student_id = ? WHERE e.status = 'published' ");
        List<Object> params = new ArrayList<>();
        params.add(studentId);
        if (courseId != null) {
            sql.append("AND e.course_id = ? ");
            params.add(courseId);
        }
        sql.append("ORDER BY e.id DESC");

        List<ExamListRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ExamRow exam = mapExam(rs);
                    int attempts = countAttempts(connection, exam.id(), studentId);
                    Integer score = lastScore(connection, exam.id(), studentId);
                    boolean inProgress = findActiveAttempt(connection, exam.id(), studentId) != null;
                    result.add(new ExamListRow(exam, attempts, score, inProgress));
                }
            }
        }
        return result;
    }

    public static int countAttempts(Connection connection, long examId, long studentId)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM exam_attempts WHERE exam_id = ? AND student_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, examId);
            ps.setLong(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public static Integer lastScore(Connection connection, long examId, long studentId)
            throws SQLException {
        String sql = "SELECT COALESCE(total_score, objective_score) AS score FROM exam_attempts "
                + "WHERE exam_id = ? AND student_id = ? AND status IN ('submitted', 'expired') "
                + "ORDER BY submitted_at DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, examId);
            ps.setLong(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                int value = rs.getInt("score");
                return rs.wasNull() ? null : value;
            }
        }
    }

    public static ExamRow findExam(Connection connection, long examId) throws SQLException {
        String sql = "SELECT " + EXAM_COLUMNS + "WHERE e.id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, examId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapExam(rs) : null;
            }
        }
    }

    public static List<QuestionRow> loadQuestions(Connection connection, long examId)
            throws SQLException {
        String sql = "SELECT q.id, q.question_type, q.stem, q.analysis, q.knowledge_tag, "
                + "eq.score AS exam_score FROM exam_questions eq "
                + "JOIN questions q ON q.id = eq.question_id WHERE eq.exam_id = ? "
                + "ORDER BY eq.sort_order";
        List<QuestionRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, examId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long questionId = rs.getLong("id");
                    result.add(new QuestionRow(questionId, rs.getString("question_type"),
                            rs.getString("stem"), rs.getString("analysis"),
                            rs.getString("knowledge_tag"), rs.getInt("exam_score"),
                            loadOptions(connection, questionId)));
                }
            }
        }
        return result;
    }

    public static List<OptionRow> loadOptions(Connection connection, long questionId)
            throws SQLException {
        String sql = "SELECT option_key, content, is_correct FROM question_options "
                + "WHERE question_id = ? ORDER BY sort_order";
        List<OptionRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, questionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new OptionRow(rs.getString("option_key"), rs.getString("content"),
                            rs.getBoolean("is_correct")));
                }
            }
        }
        return result;
    }

    public static AttemptRow findAttempt(Connection connection, long attemptId) throws SQLException {
        String sql = "SELECT id, exam_id, student_id, attempt_no, status, started_at, deadline_at, "
                + "submitted_at, objective_score, subjective_score, total_score, graded "
                + "FROM exam_attempts WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, attemptId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapAttempt(rs) : null;
            }
        }
    }

    private static AttemptRow mapAttempt(ResultSet rs) throws SQLException {
        return new AttemptRow(rs.getLong("id"), rs.getLong("exam_id"), rs.getLong("student_id"),
                rs.getInt("attempt_no"), rs.getString("status"),
                rs.getObject("started_at", LocalDateTime.class),
                rs.getObject("deadline_at", LocalDateTime.class),
                rs.getObject("submitted_at", LocalDateTime.class),
                rs.getInt("objective_score"),
                (Integer) rs.getObject("subjective_score"),
                (Integer) rs.getObject("total_score"),
                rs.getBoolean("graded"));
    }

    public static AttemptRow findActiveAttempt(Connection connection, long examId, long studentId)
            throws SQLException {
        String sql = "SELECT id FROM exam_attempts WHERE exam_id = ? AND student_id = ? "
                + "AND status = 'in_progress' ORDER BY id DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, examId);
            ps.setLong(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? findAttempt(connection, rs.getLong(1)) : null;
            }
        }
    }

    public static long createAttempt(Connection connection, long examId, long studentId,
                                     int attemptNo, LocalDateTime deadlineAt) throws SQLException {
        String sql = "INSERT INTO exam_attempts (exam_id, student_id, attempt_no, status, started_at, "
                + "deadline_at, objective_score, graded) VALUES (?, ?, ?, 'in_progress', ?, ?, 0, FALSE)";
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, examId);
            ps.setLong(2, studentId);
            ps.setInt(3, attemptNo);
            ps.setObject(4, TimeUtil.utcNow());
            ps.setObject(5, deadlineAt);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public static Map<Long, String> loadSavedAnswers(Connection connection, long attemptId)
            throws SQLException {
        String sql = "SELECT question_id, answer_text FROM exam_answers WHERE attempt_id = ?";
        Map<Long, String> result = new LinkedHashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, attemptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getLong("question_id"), rs.getString("answer_text"));
                }
            }
        }
        return result;
    }

    public static List<AnswerRow> loadAnswers(Connection connection, long attemptId)
            throws SQLException {
        String sql = "SELECT id, attempt_id, question_id, answer_text, is_correct, score, graded, "
                + "answered_at FROM exam_answers WHERE attempt_id = ?";
        List<AnswerRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, attemptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new AnswerRow(rs.getLong("id"), rs.getLong("attempt_id"),
                            rs.getLong("question_id"), rs.getString("answer_text"),
                            (Boolean) rs.getObject("is_correct"),
                            (Integer) rs.getObject("score"),
                            rs.getBoolean("graded"),
                            rs.getObject("answered_at", LocalDateTime.class)));
                }
            }
        }
        return result;
    }

    /** 保存单题答案（唯一约束保证一题一答），已提交答卷不再写入。 */
    public static void saveAnswer(Connection connection, long attemptId, long questionId,
                                  String answer) throws SQLException {
        String sql = "INSERT INTO exam_answers (attempt_id, question_id, answer_text, answered_at) "
                + "VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE answer_text = VALUES(answer_text), "
                + "answered_at = VALUES(answered_at)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, attemptId);
            ps.setLong(2, questionId);
            ps.setString(3, answer);
            ps.setObject(4, TimeUtil.utcNow());
            ps.executeUpdate();
        }
    }

    public static void updateAnswerGrade(Connection connection, long answerId, boolean correct,
                                         int score) throws SQLException {
        String sql = "UPDATE exam_answers SET is_correct = ?, score = ?, graded = TRUE "
                + "WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setBoolean(1, correct);
            ps.setInt(2, score);
            ps.setLong(3, answerId);
            ps.executeUpdate();
        }
    }

    public static void markAttemptSubmitted(Connection connection, long attemptId,
                                            boolean expired, int objectiveScore,
                                            Integer totalScore, boolean graded) throws SQLException {
        String sql = "UPDATE exam_attempts SET status = ?, submitted_at = ?, objective_score = ?, "
                + "total_score = ?, graded = ? WHERE id = ? AND status = 'in_progress'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, expired ? "expired" : "submitted");
            ps.setObject(2, TimeUtil.utcNow());
            ps.setInt(3, objectiveScore);
            if (totalScore == null) {
                ps.setNull(4, java.sql.Types.INTEGER);
            } else {
                ps.setInt(4, totalScore);
            }
            ps.setBoolean(5, graded);
            ps.setLong(6, attemptId);
            if (ps.executeUpdate() == 0) {
                throw com.zhixing.smartlearning.exception.ApiException.duplicateSubmit();
            }
        }
    }

    public static void updateAttemptScores(Connection connection, long attemptId, int objectiveScore,
                                           Integer subjectiveScore, Integer totalScore,
                                           boolean graded) throws SQLException {
        String sql = "UPDATE exam_attempts SET objective_score = ?, subjective_score = ?, "
                + "total_score = ?, graded = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, objectiveScore);
            if (subjectiveScore == null) {
                ps.setNull(2, java.sql.Types.INTEGER);
            } else {
                ps.setInt(2, subjectiveScore);
            }
            if (totalScore == null) {
                ps.setNull(3, java.sql.Types.INTEGER);
            } else {
                ps.setInt(3, totalScore);
            }
            ps.setBoolean(4, graded);
            ps.setLong(5, attemptId);
            ps.executeUpdate();
        }
    }

    public static List<ExamListRow> listSubmittedForStudent(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT " + EXAM_COLUMNS + "JOIN exam_attempts a ON a.exam_id = e.id "
                + "WHERE a.student_id = ? AND a.status IN ('submitted', 'expired') "
                + "ORDER BY a.submitted_at DESC";
        List<ExamListRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ExamRow exam = mapExam(rs);
                    result.add(new ExamListRow(exam, countAttempts(connection, exam.id(), studentId),
                            lastScore(connection, exam.id(), studentId),
                            findActiveAttempt(connection, exam.id(), studentId) != null));
                }
            }
        }
        return result;
    }

    public record ScoreRow(long attemptId, String examTitle, String courseTitle, Integer score,
                           int totalScore, LocalDateTime submittedAt, int durationMinutes) {
    }

    public static List<ScoreRow> listScoreRecords(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT a.id, e.title AS exam_title, c.title AS course_title, "
                + "COALESCE(a.total_score, a.objective_score) AS score, e.total_score, "
                + "a.submitted_at, e.duration_minutes, a.status "
                + "FROM exam_attempts a JOIN exams e ON e.id = a.exam_id "
                + "JOIN courses c ON c.id = e.course_id "
                + "WHERE a.student_id = ? AND a.status IN ('submitted', 'expired') "
                + "AND (e.exam_type = 'practice' OR e.result_released = TRUE) "
                + "ORDER BY a.submitted_at DESC";
        List<ScoreRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int score = rs.getInt("score");
                    Integer nullable = rs.wasNull() ? null : score;
                    result.add(new ScoreRow(rs.getLong("id"), rs.getString("exam_title"),
                            rs.getString("course_title"), nullable, rs.getInt("total_score"),
                            rs.getObject("submitted_at", LocalDateTime.class),
                            rs.getInt("duration_minutes")));
                }
            }
        }
        return result;
    }

    public record WrongRow(long questionId, String courseTitle, String knowledgeTag, String stem,
                           String myAnswer, String correctAnswer, String analysis) {
    }

    /** 错题：仅来自已发布结果的考试（练习卷默认发布），且客观题判定错误。 */
    public static List<WrongRow> listWrongQuestions(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT q.id, c.title AS course_title, q.knowledge_tag, q.stem, "
                + "ea.answer_text, q.analysis FROM exam_answers ea "
                + "JOIN exam_attempts a ON a.id = ea.attempt_id "
                + "JOIN exams e ON e.id = a.exam_id "
                + "JOIN questions q ON q.id = ea.question_id "
                + "JOIN courses c ON c.id = e.course_id "
                + "WHERE a.student_id = ? AND a.status IN ('submitted', 'expired') "
                + "AND e.result_released = TRUE AND ea.is_correct = FALSE "
                + "ORDER BY a.submitted_at DESC LIMIT 200";
        List<WrongRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long questionId = rs.getLong("id");
                    result.add(new WrongRow(questionId, rs.getString("course_title"),
                            rs.getString("knowledge_tag"), rs.getString("stem"),
                            rs.getString("answer_text"),
                            correctAnswerText(connection, questionId),
                            rs.getString("analysis")));
                }
            }
        }
        return result;
    }

    public static String correctAnswerText(Connection connection, long questionId)
            throws SQLException {
        StringBuilder builder = new StringBuilder();
        for (OptionRow option : loadOptions(connection, questionId)) {
            if (option.correct()) {
                if (!builder.isEmpty()) {
                    builder.append(" / ");
                }
                builder.append("ANSWER".equals(option.key()) || "REFERENCE".equals(option.key())
                        ? option.content() : option.key() + ". " + option.content());
            }
        }
        return builder.toString();
    }

    // ------------------------------------------------------------------
    // 教师端
    // ------------------------------------------------------------------
    public static long insertQuestion(Connection connection, long courseId, long teacherId,
                                      String type, String stem, String analysis, String tag,
                                      int score, List<OptionRow> options) throws SQLException {
        CourseDao.requireCourseOwner(connection, courseId, teacherId);
        String sql = "INSERT INTO questions (course_id, teacher_id, question_type, stem, analysis, "
                + "knowledge_tag, score, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        long questionId;
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, courseId);
            ps.setLong(2, teacherId);
            ps.setString(3, type);
            ps.setString(4, stem);
            ps.setString(5, analysis);
            ps.setString(6, tag);
            ps.setInt(7, score);
            ps.setObject(8, now);
            ps.setObject(9, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                questionId = keys.getLong(1);
            }
        }
        String optionSql = "INSERT INTO question_options (question_id, option_key, content, "
                + "is_correct, sort_order) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(optionSql)) {
            int order = 1;
            for (OptionRow option : options) {
                ps.setLong(1, questionId);
                ps.setString(2, option.key());
                ps.setString(3, option.content());
                ps.setBoolean(4, option.correct());
                ps.setInt(5, order++);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        return questionId;
    }

    public static long insertExam(Connection connection, long courseId, long teacherId, String title,
                                  String description, String type, int durationMinutes,
                                  int totalScore, int passScore, int maxAttempts) throws SQLException {
        CourseDao.requireCourseOwner(connection, courseId, teacherId);
        String sql = "INSERT INTO exams (course_id, teacher_id, title, description, exam_type, "
                + "duration_minutes, total_score, pass_score, max_attempts, status, result_released, "
                + "created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'draft', FALSE, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, courseId);
            ps.setLong(2, teacherId);
            ps.setString(3, title);
            ps.setString(4, description);
            ps.setString(5, type);
            ps.setInt(6, durationMinutes);
            ps.setInt(7, totalScore);
            ps.setInt(8, passScore);
            ps.setInt(9, maxAttempts);
            ps.setObject(10, now);
            ps.setObject(11, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public static void addExamQuestion(Connection connection, long examId, long questionId,
                                       int score, int sortOrder) throws SQLException {
        String sql = "INSERT INTO exam_questions (exam_id, question_id, sort_order, score) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, examId);
            ps.setLong(2, questionId);
            ps.setInt(3, sortOrder);
            ps.setInt(4, score);
            ps.executeUpdate();
        }
    }

    public static void publishExam(Connection connection, long examId, long teacherId)
            throws SQLException {
        String sql = "UPDATE exams SET status = 'published', updated_at = ? "
                + "WHERE id = ? AND teacher_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, TimeUtil.utcNow());
            ps.setLong(2, examId);
            ps.setLong(3, teacherId);
            if (ps.executeUpdate() == 0) {
                throw com.zhixing.smartlearning.exception.ApiException.notCourseOwner();
            }
        }
    }

    public static void releaseResult(Connection connection, long examId, long teacherId)
            throws SQLException {
        String sql = "UPDATE exams SET result_released = TRUE, updated_at = ? "
                + "WHERE id = ? AND teacher_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, TimeUtil.utcNow());
            ps.setLong(2, examId);
            ps.setLong(3, teacherId);
            if (ps.executeUpdate() == 0) {
                throw com.zhixing.smartlearning.exception.ApiException.notCourseOwner();
            }
        }
    }

    public static void gradeSubjectiveAnswer(Connection connection, long answerId, int score)
            throws SQLException {
        String sql = "UPDATE exam_answers SET score = ?, graded = TRUE, is_correct = NULL "
                + "WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, score);
            ps.setLong(2, answerId);
            ps.executeUpdate();
        }
    }

    public static Map<String, Object> attemptScoreSummary(Connection connection, long attemptId)
            throws SQLException {
        String sql = "SELECT COALESCE(SUM(CASE WHEN q.question_type IN "
                + "('single','multiple','judge','blank') THEN COALESCE(ea.score, 0) ELSE 0 END), 0) "
                + "AS objective, "
                + "COALESCE(SUM(CASE WHEN q.question_type = 'short' THEN COALESCE(ea.score, 0) "
                + "ELSE 0 END), 0) AS subjective, "
                + "SUM(CASE WHEN q.question_type = 'short' AND ea.graded = FALSE THEN 1 ELSE 0 END) "
                + "AS pending FROM exam_answers ea JOIN questions q ON q.id = ea.question_id "
                + "WHERE ea.attempt_id = ?";
        Map<String, Object> result = new HashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, attemptId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                result.put("objective", rs.getInt("objective"));
                result.put("subjective", rs.getInt("subjective"));
                result.put("pending", rs.getInt("pending"));
            }
        }
        return result;
    }

    public static void markAttemptExpiredIfNeeded(Connection connection, AttemptRow attempt)
            throws SQLException {
        if (!"in_progress".equals(attempt.status())) {
            return;
        }
        if (attempt.deadlineAt().isAfter(TimeUtil.utcNow())) {
            return;
        }
        String sql = "UPDATE exam_attempts SET status = 'expired', submitted_at = deadline_at "
                + "WHERE id = ? AND status = 'in_progress'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, attempt.id());
            ps.executeUpdate();
        }
    }

    /** 知识点掌握度：按知识点聚合客观题作答正确率。 */
    public static List<Map<String, Object>> knowledgeStats(Connection connection, long studentId,
                                                           long courseId) throws SQLException {
        String sql = "SELECT COALESCE(NULLIF(q.knowledge_tag, ''), '未分类') AS tag, "
                + "COUNT(*) AS total, "
                + "SUM(CASE WHEN ea.is_correct = TRUE THEN 1 ELSE 0 END) AS correct "
                + "FROM exam_answers ea JOIN exam_attempts a ON a.id = ea.attempt_id "
                + "JOIN exams e ON e.id = a.exam_id JOIN questions q ON q.id = ea.question_id "
                + "WHERE a.student_id = ? AND e.course_id = ? AND ea.graded = TRUE "
                + "GROUP BY tag ORDER BY total DESC LIMIT 8";
        List<Map<String, Object>> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int total = rs.getInt("total");
                    int correct = rs.getInt("correct");
                    Map<String, Object> row = new HashMap<>();
                    row.put("tag", rs.getString("tag"));
                    row.put("total", total);
                    row.put("correct", correct);
                    row.put("accuracy", total > 0 ? correct * 100 / total : 0);
                    row.put("wrong", total - correct);
                    result.add(row);
                }
            }
        }
        return result;
    }

    /** 某课程已发布考试的成绩趋势（仅已出分/已发布结果）。 */
    public record TrendRow(String label, int score, LocalDateTime submittedAt) {
    }

    public static List<TrendRow> scoreTrend(Connection connection, long studentId, long courseId)
            throws SQLException {
        String sql = "SELECT COALESCE(a.total_score, a.objective_score) AS score, a.submitted_at "
                + "FROM exam_attempts a JOIN exams e ON e.id = a.exam_id "
                + "WHERE a.student_id = ? AND e.course_id = ? "
                + "AND a.status IN ('submitted', 'expired') "
                + "AND (e.exam_type = 'practice' OR e.result_released = TRUE) "
                + "ORDER BY a.submitted_at LIMIT 12";
        List<TrendRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Integer score = (Integer) rs.getObject("score");
                    LocalDateTime submittedAt = rs.getObject("submitted_at", LocalDateTime.class);
                    if (score != null && submittedAt != null) {
                        result.add(new TrendRow(TimeUtil.toDateText(submittedAt), score, submittedAt));
                    }
                }
            }
        }
        return result;
    }

    /** 学生已出分成绩的平均分（用于学情总览）。 */
    public static int averageScore(Connection connection, long studentId, LocalDateTime from)
            throws SQLException {
        String sql = "SELECT AVG(COALESCE(a.total_score, a.objective_score)) AS avg_score "
                + "FROM exam_attempts a JOIN exams e ON e.id = a.exam_id "
                + "WHERE a.student_id = ? AND a.status IN ('submitted', 'expired') "
                + "AND (e.exam_type = 'practice' OR e.result_released = TRUE) "
                + (from == null ? "" : "AND a.submitted_at >= ? ");
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            if (from != null) {
                ps.setObject(2, from);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return 0;
                }
                int value = rs.getInt("avg_score");
                return rs.wasNull() ? 0 : value;
            }
        }
    }

    /** 已发布考试总数与已完成数量（用于任务完成率）。 */
    public static int[] examTaskStats(Connection connection, long studentId) throws SQLException {
        String sql = "SELECT COUNT(DISTINCT e.id) AS total, "
                + "COUNT(DISTINCT CASE WHEN a.status IN ('submitted', 'expired') THEN e.id END) "
                + "AS done FROM exams e "
                + "JOIN course_enrollments en ON en.course_id = e.course_id AND en.student_id = ? "
                + "LEFT JOIN exam_attempts a ON a.exam_id = e.id AND a.student_id = ? "
                + "WHERE e.status = 'published'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new int[]{rs.getInt("total"), rs.getInt("done")};
            }
        }
    }

    // ------------------------------------------------------------------
    // 风控记录（切后台 / 多窗口 / 分屏，仅记录不做拦截）
    // ------------------------------------------------------------------

    public record RiskEventRow(long id, String eventType, LocalDateTime occurredAt,
                               String detail) {
    }

    public static void insertRiskEvent(Connection connection, long attemptId, long examId,
                                       long studentId, String eventType,
                                       LocalDateTime occurredAt, String detail) throws SQLException {
        String sql = "INSERT INTO exam_risk_record (attempt_id, exam_id, student_id, event_type, "
                + "occurred_at, detail) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, attemptId);
            ps.setLong(2, examId);
            ps.setLong(3, studentId);
            ps.setString(4, eventType);
            ps.setObject(5, occurredAt);
            ps.setString(6, detail);
            ps.executeUpdate();
        }
    }

    public static List<RiskEventRow> loadRiskEvents(Connection connection, long attemptId)
            throws SQLException {
        String sql = "SELECT id, event_type, occurred_at, detail FROM exam_risk_record "
                + "WHERE attempt_id = ? ORDER BY occurred_at, id";
        List<RiskEventRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, attemptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    java.sql.Timestamp ts = rs.getTimestamp("occurred_at");
                    result.add(new RiskEventRow(rs.getLong("id"), rs.getString("event_type"),
                            ts == null ? null : ts.toLocalDateTime(), rs.getString("detail")));
                }
            }
        }
        return result;
    }

    /** 扫描已过截止时间但仍处于进行中的答卷，用于服务端到点自动强制提交。 */
    public static List<Long> findExpiredActiveAttemptIds(Connection connection) throws SQLException {
        String sql = "SELECT id FROM exam_attempts WHERE status = 'in_progress' "
                + "AND deadline_at <= ?";
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, TimeUtil.utcNow());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong("id"));
                }
            }
        }
        return ids;
    }
}

