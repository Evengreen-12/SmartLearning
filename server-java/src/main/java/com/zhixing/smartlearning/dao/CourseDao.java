package com.zhixing.smartlearning.dao;

import com.zhixing.smartlearning.dto.business.CourseDtos;
import com.zhixing.smartlearning.util.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 课程 / 章节 / 课时 / 资料 / 订阅的 JDBC 数据访问。
 */
public final class CourseDao {

    private CourseDao() {
    }

    /** 课程行（内部传输对象，由 Service 转换为 DTO）。 */
    public record CourseRow(long id, long teacherId, String title, String coverUrl, String summary,
                            String objectives, String difficulty, String targetAudience,
                            String status, String teacherName, String categoryName, Long categoryId,
                            int popularity, LocalDateTime publishedAt,
                            String courseType, java.math.BigDecimal price, String coverImg,
                            LocalDateTime updatedAt) {
    }

    /** 教师课程管理行：课程 + 已选课学生数。 */
    public record TeacherCourseRow(CourseRow course, int studentCount) {
    }

    /** 教师端章节 / 课时 / 资料行。 */
    public record TeacherChapterRow(long id, long courseId, String title, int sortOrder) {
    }

    public record TeacherLessonRow(long id, long courseId, long chapterId, String title,
                                   String videoUrl, int durationSeconds, String description,
                                   int sortOrder) {
    }

    public record TeacherResourceRow(long id, long courseId, Long lessonId, String title,
                                     String fileUrl, String fileType, long sizeBytes) {
    }

    private static final String COURSE_COLUMNS_BASE =
            "c.id, c.teacher_id, c.title, c.cover_url, c.summary, c.objectives, c.difficulty, "
                    + "c.target_audience, c.status, u.display_name AS teacher_name, "
                    + "cc.name AS category_name, c.category_id, c.popularity, c.published_at, "
                    + "c.course_type, c.price, COALESCE(c.cover_img, c.cover_url) AS cover_img, "
                    + "c.updated_at ";

    public record LessonRow(long id, long courseId, long chapterId, String title, String videoUrl,
                            int durationSeconds, String description, String courseTitle,
                            String chapterTitle) {
    }

    public record ChapterRow(long id, long courseId, String title) {
    }

    private static final String COURSE_COLUMNS =
            COURSE_COLUMNS_BASE
                    + "FROM courses c JOIN users u ON u.id = c.teacher_id "
                    + "LEFT JOIN course_categories cc ON cc.id = c.category_id ";

    private static CourseRow mapCourse(ResultSet rs) throws SQLException {
        return new CourseRow(
                rs.getLong("id"),
                rs.getLong("teacher_id"),
                rs.getString("title"),
                rs.getString("cover_url"),
                rs.getString("summary"),
                rs.getString("objectives"),
                rs.getString("difficulty"),
                rs.getString("target_audience"),
                rs.getString("status"),
                rs.getString("teacher_name"),
                rs.getString("category_name"),
                (Long) rs.getObject("category_id"),
                rs.getInt("popularity"),
                rs.getObject("published_at", LocalDateTime.class),
                rs.getString("course_type"),
                rs.getBigDecimal("price"),
                rs.getString("cover_img"),
                rs.getObject("updated_at", LocalDateTime.class));
    }

    // ------------------------------------------------------------------
    // 分类
    // ------------------------------------------------------------------
    public static List<CourseDtos.CategoryDto> listCategories(Connection connection)
            throws SQLException {
        String sql = "SELECT id, name FROM course_categories ORDER BY sort_order, id";
        List<CourseDtos.CategoryDto> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new CourseDtos.CategoryDto(rs.getLong("id"), rs.getString("name")));
            }
        }
        return result;
    }

    /** 课程分类是否存在（写入课程前做前置校验，避免外键异常直接变成 500）。 */
    public static boolean categoryExists(Connection connection, long categoryId)
            throws SQLException {
        String sql = "SELECT 1 FROM course_categories WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // ------------------------------------------------------------------
    // 课程列表
    // ------------------------------------------------------------------
    public static List<CourseRow> searchCourses(Connection connection, String keyword,
                                                Long categoryId, boolean hot, int limit, int offset)
            throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT ").append(COURSE_COLUMNS)
                .append("WHERE c.status = 'published' ");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append("AND (c.title LIKE ? OR u.display_name LIKE ? OR c.summary LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (categoryId != null) {
            sql.append("AND c.category_id = ? ");
            params.add(categoryId);
        }
        sql.append(hot ? "ORDER BY c.popularity DESC, c.published_at DESC, c.id DESC "
                : "ORDER BY c.published_at DESC, c.id DESC ");
        sql.append("LIMIT ? OFFSET ?");
        params.add(limit);
        params.add(offset);

        List<CourseRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapCourse(rs));
                }
            }
        }
        return result;
    }

    public static int countCourses(Connection connection, String keyword, Long categoryId)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM courses c JOIN users u ON u.id = c.teacher_id "
                        + "WHERE c.status = 'published' ");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append("AND (c.title LIKE ? OR u.display_name LIKE ? OR c.summary LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        if (categoryId != null) {
            sql.append("AND c.category_id = ? ");
            params.add(categoryId);
        }
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public static CourseRow findCourse(Connection connection, long courseId) throws SQLException {
        String sql = "SELECT " + COURSE_COLUMNS + "WHERE c.id = ? AND c.status = 'published'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapCourse(rs) : null;
            }
        }
    }

    public static CourseRow findCourseAnyStatus(Connection connection, long courseId)
            throws SQLException {
        String sql = "SELECT " + COURSE_COLUMNS + "WHERE c.id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapCourse(rs) : null;
            }
        }
    }

    public static List<CourseRow> listPublishedCourses(Connection connection) throws SQLException {
        String sql = "SELECT " + COURSE_COLUMNS
                + "WHERE c.status = 'published' ORDER BY c.popularity DESC, c.id DESC";
        List<CourseRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(mapCourse(rs));
            }
        }
        return result;
    }

    // ------------------------------------------------------------------
    // 订阅
    // ------------------------------------------------------------------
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

    public static boolean isCourseOwner(Connection connection, long courseId, long teacherId)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM courses WHERE id = ? AND teacher_id = ?")) {
            ps.setLong(1, courseId);
            ps.setLong(2, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 幂等订阅：唯一约束保证不产生重复记录，返回是否本次新增。 */
    public static boolean enroll(Connection connection, long courseId, long studentId)
            throws SQLException {
        String sql = "INSERT IGNORE INTO course_enrollments (course_id, student_id, enrolled_at) "
                + "VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            ps.setLong(2, studentId);
            ps.setObject(3, TimeUtil.utcNow());
            return ps.executeUpdate() > 0;
        }
    }

    public static Set<Long> enrolledCourseIds(Connection connection, long studentId)
            throws SQLException {
        Set<Long> ids = new LinkedHashSet<>();
        String sql = "SELECT course_id FROM course_enrollments WHERE student_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    /** 已订阅（关注）的课程 id 集合。订阅 ≠ 拥有权限，付费课程还需购买。 */
    public static Set<Long> subscribedCourseIds(Connection connection, long studentId)
            throws SQLException {
        Set<Long> ids = new LinkedHashSet<>();
        String sql = "SELECT course_id FROM course_subscribe WHERE student_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    // ------------------------------------------------------------------
    // 章节 / 课时
    // ------------------------------------------------------------------
    public static List<CourseDtos.ChapterDto> listChapters(Connection connection, long courseId,
                                                           long studentId) throws SQLException {
        String sql = "SELECT ch.id AS chapter_id, ch.title AS chapter_title, l.id AS lesson_id, "
                + "l.title AS lesson_title, l.duration_seconds, "
                + "CASE WHEN lp.completed = TRUE THEN 1 ELSE 0 END AS completed "
                + "FROM course_chapters ch "
                + "LEFT JOIN course_lessons l ON l.chapter_id = ch.id "
                + "LEFT JOIN learning_progress lp ON lp.lesson_id = l.id AND lp.student_id = ? "
                + "WHERE ch.course_id = ? ORDER BY ch.sort_order, l.sort_order";
        // 必须保持 SQL 的 sort_order 顺序，HashMap 会打乱章节目录
        Map<Long, List<CourseDtos.LessonBriefDto>> lessonsByChapter = new LinkedHashMap<>();
        List<CourseDtos.ChapterDto> chapters = new ArrayList<>();
        Map<Long, String> chapterTitles = new LinkedHashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long chapterId = rs.getLong("chapter_id");
                    chapterTitles.putIfAbsent(chapterId, rs.getString("chapter_title"));
                    List<CourseDtos.LessonBriefDto> lessons =
                            lessonsByChapter.computeIfAbsent(chapterId, key -> new ArrayList<>());
                    long lessonId = rs.getLong("lesson_id");
                    if (!rs.wasNull()) {
                        lessons.add(new CourseDtos.LessonBriefDto(lessonId,
                                rs.getString("lesson_title"), rs.getInt("duration_seconds"),
                                rs.getInt("completed") == 1));
                    }
                }
            }
        }
        for (Map.Entry<Long, List<CourseDtos.LessonBriefDto>> entry : lessonsByChapter.entrySet()) {
            chapters.add(new CourseDtos.ChapterDto(entry.getKey(),
                    chapterTitles.get(entry.getKey()), entry.getValue()));
        }
        return chapters;
    }

    public static List<CourseDtos.ResourceDto> listResources(Connection connection, long courseId,
                                                             long studentId) throws SQLException {
        String sql = "SELECT r.id, r.title, r.file_url, r.file_type, r.required, r.withdrawn, "
                + "CASE WHEN rc.id IS NULL THEN 0 ELSE 1 END AS completed "
                + "FROM course_resources r "
                + "LEFT JOIN resource_completion rc ON rc.resource_id = r.id AND rc.student_id = ? "
                + "WHERE r.course_id = ? AND r.withdrawn = FALSE ORDER BY r.required DESC, r.id";
        List<CourseDtos.ResourceDto> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new CourseDtos.ResourceDto(
                            rs.getLong("id"), rs.getString("title"), rs.getString("file_url"),
                            rs.getString("file_type"), rs.getBoolean("required"),
                            rs.getInt("completed") == 1, rs.getBoolean("withdrawn")));
                }
            }
        }
        return result;
    }

    /** 课时详情用：只返回挂在该课时下的资料。 */
    public static List<CourseDtos.ResourceDto> listLessonResources(Connection connection,
                                                                   long lessonId,
                                                                   long studentId)
            throws SQLException {
        String sql = "SELECT r.id, r.title, r.file_url, r.file_type, r.required, r.withdrawn, "
                + "CASE WHEN rc.id IS NULL THEN 0 ELSE 1 END AS completed "
                + "FROM course_resources r "
                + "LEFT JOIN resource_completion rc ON rc.resource_id = r.id AND rc.student_id = ? "
                + "WHERE r.lesson_id = ? AND r.withdrawn = FALSE ORDER BY r.required DESC, r.id";
        List<CourseDtos.ResourceDto> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, lessonId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new CourseDtos.ResourceDto(
                            rs.getLong("id"), rs.getString("title"), rs.getString("file_url"),
                            rs.getString("file_type"), rs.getBoolean("required"),
                            rs.getInt("completed") == 1, rs.getBoolean("withdrawn")));
                }
            }
        }
        return result;
    }

    /** 课时详情用：课程级通用资料（未绑定到具体课时）。 */
    public static List<CourseDtos.ResourceDto> listCourseLevelResources(Connection connection,
                                                                       long courseId,
                                                                       long studentId)
            throws SQLException {
        String sql = "SELECT r.id, r.title, r.file_url, r.file_type, r.required, r.withdrawn, "
                + "CASE WHEN rc.id IS NULL THEN 0 ELSE 1 END AS completed "
                + "FROM course_resources r "
                + "LEFT JOIN resource_completion rc ON rc.resource_id = r.id AND rc.student_id = ? "
                + "WHERE r.course_id = ? AND r.lesson_id IS NULL AND r.withdrawn = FALSE "
                + "ORDER BY r.required DESC, r.id";
        List<CourseDtos.ResourceDto> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new CourseDtos.ResourceDto(
                            rs.getLong("id"), rs.getString("title"), rs.getString("file_url"),
                            rs.getString("file_type"), rs.getBoolean("required"),
                            rs.getInt("completed") == 1, rs.getBoolean("withdrawn")));
                }
            }
        }
        return result;
    }

    public static ChapterRow findChapter(Connection connection, long chapterId) throws SQLException {
        String sql = "SELECT id, course_id, title FROM course_chapters WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, chapterId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new ChapterRow(rs.getLong("id"), rs.getLong("course_id"),
                        rs.getString("title"));
            }
        }
    }

    public static LessonRow findLesson(Connection connection, long lessonId) throws SQLException {
        String sql = "SELECT l.id, l.course_id, l.chapter_id, l.title, l.video_url, "
                + "l.duration_seconds, l.description, c.title AS course_title, "
                + "ch.title AS chapter_title FROM course_lessons l "
                + "JOIN courses c ON c.id = l.course_id "
                + "JOIN course_chapters ch ON ch.id = l.chapter_id WHERE l.id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, lessonId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new LessonRow(rs.getLong("id"), rs.getLong("course_id"),
                        rs.getLong("chapter_id"), rs.getString("title"), rs.getString("video_url"),
                        rs.getInt("duration_seconds"), rs.getString("description"),
                        rs.getString("course_title"), rs.getString("chapter_title"));
            }
        }
    }

    /** 课程内课时顺序列表：按章节顺序与课时顺序排列。 */
    public static List<Long> orderedLessonIds(Connection connection, long courseId)
            throws SQLException {
        String sql = "SELECT l.id FROM course_lessons l JOIN course_chapters ch ON ch.id = l.chapter_id "
                + "WHERE l.course_id = ? ORDER BY ch.sort_order, l.sort_order";
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    // ------------------------------------------------------------------
    // 我的课程
    // ------------------------------------------------------------------
    public record MyCourseRow(CourseRow course, int totalLessons, int completedLessons,
                              LocalDateTime lastStudiedAt, String lastLessonTitle,
                              LocalDateTime enrolledAt) {
    }

    public static List<MyCourseRow> listMyCourses(Connection connection, long studentId)
            throws SQLException {
        String sql = "SELECT e.course_id, e.enrolled_at FROM course_enrollments e "
                + "WHERE e.student_id = ? ORDER BY e.enrolled_at DESC";
        List<long[]> courseIds = new ArrayList<>();
        Map<Long, LocalDateTime> enrolledAt = new HashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long courseId = rs.getLong("course_id");
                    courseIds.add(new long[]{courseId});
                    enrolledAt.put(courseId, rs.getObject("enrolled_at", LocalDateTime.class));
                }
            }
        }

        Map<Long, int[]> lessonStats = new HashMap<>();
        String lessonSql = "SELECT l.course_id, COUNT(*) AS total, "
                + "SUM(CASE WHEN lp.completed = TRUE THEN 1 ELSE 0 END) AS done "
                + "FROM course_lessons l LEFT JOIN learning_progress lp "
                + "ON lp.lesson_id = l.id AND lp.student_id = ? GROUP BY l.course_id";
        try (PreparedStatement ps = connection.prepareStatement(lessonSql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lessonStats.put(rs.getLong("course_id"),
                            new int[]{rs.getInt("total"), rs.getInt("done")});
                }
            }
        }

        Map<Long, LocalDateTime> lastStudied = new HashMap<>();
        Map<Long, String> lastLessonTitle = new HashMap<>();
        String lastSql = "SELECT lp.course_id, lp.last_studied_at, l.title FROM learning_progress lp "
                + "JOIN course_lessons l ON l.id = lp.lesson_id "
                + "WHERE lp.student_id = ? ORDER BY lp.last_studied_at DESC";
        try (PreparedStatement ps = connection.prepareStatement(lastSql)) {
            ps.setLong(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long courseId = rs.getLong("course_id");
                    if (!lastStudied.containsKey(courseId)) {
                        lastStudied.put(courseId, rs.getObject("last_studied_at",
                                LocalDateTime.class));
                        lastLessonTitle.put(courseId, rs.getString("title"));
                    }
                }
            }
        }

        List<MyCourseRow> result = new ArrayList<>();
        for (long[] pair : courseIds) {
            long courseId = pair[0];
            CourseRow course = findCourse(connection, courseId);
            if (course == null) {
                continue;
            }
            int[] stats = lessonStats.getOrDefault(courseId, new int[]{0, 0});
            result.add(new MyCourseRow(course, stats[0], stats[1], lastStudied.get(courseId),
                    lastLessonTitle.get(courseId), enrolledAt.get(courseId)));
        }
        return result;
    }

    // ------------------------------------------------------------------
    // 教师端写入
    // ------------------------------------------------------------------
    public static long insertCourse(Connection connection, long teacherId, String title,
                                    String summary, String coverUrl, Long categoryId,
                                    String objectives, String targetAudience, String difficulty)
            throws SQLException {
        String sql = "INSERT INTO courses (category_id, teacher_id, title, summary, cover_url, "
                + "objectives, target_audience, difficulty, status, popularity, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'draft', 0, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            if (categoryId == null) {
                ps.setNull(1, java.sql.Types.BIGINT);
            } else {
                ps.setLong(1, categoryId);
            }
            ps.setLong(2, teacherId);
            ps.setString(3, title);
            ps.setString(4, summary);
            ps.setString(5, coverUrl);
            ps.setString(6, objectives);
            ps.setString(7, targetAudience);
            ps.setString(8, difficulty);
            ps.setObject(9, now);
            ps.setObject(10, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public static void publishCourse(Connection connection, long courseId, long teacherId)
            throws SQLException {
        String sql = "UPDATE courses SET status = 'published', published_at = ?, updated_at = ? "
                + "WHERE id = ? AND teacher_id = ?";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, now);
            ps.setObject(2, now);
            ps.setLong(3, courseId);
            ps.setLong(4, teacherId);
            if (ps.executeUpdate() == 0) {
                throw com.zhixing.smartlearning.exception.ApiException.notCourseOwner();
            }
        }
    }

    public static void unpublishCourse(Connection connection, long courseId, long teacherId)
            throws SQLException {
        String sql = "UPDATE courses SET status = 'archived', updated_at = ? "
                + "WHERE id = ? AND teacher_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, TimeUtil.utcNow());
            ps.setLong(2, courseId);
            ps.setLong(3, teacherId);
            if (ps.executeUpdate() == 0) {
                throw com.zhixing.smartlearning.exception.ApiException.notCourseOwner();
            }
        }
    }

    public static void updateCourse(Connection connection, long courseId, long teacherId,
                                    String title, String summary, Long categoryId,
                                    String difficulty) throws SQLException {
        String sql = "UPDATE courses SET title = ?, summary = ?, category_id = ?, difficulty = ?, "
                + "updated_at = ? WHERE id = ? AND teacher_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setString(2, summary);
            if (categoryId == null) {
                ps.setNull(3, java.sql.Types.BIGINT);
            } else {
                ps.setLong(3, categoryId);
            }
            ps.setString(4, difficulty);
            ps.setObject(5, TimeUtil.utcNow());
            ps.setLong(6, courseId);
            ps.setLong(7, teacherId);
            if (ps.executeUpdate() == 0) {
                throw com.zhixing.smartlearning.exception.ApiException.notCourseOwner();
            }
        }
    }

    /** 更新课程封面地址（仅课程归属教师可改）。 */
    public static void updateCover(Connection connection, long courseId, long teacherId,
                                   String coverUrl) throws SQLException {
        String sql = "UPDATE courses SET cover_img = ?, updated_at = ? "
                + "WHERE id = ? AND teacher_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, coverUrl);
            ps.setObject(2, TimeUtil.utcNow());
            ps.setLong(3, courseId);
            ps.setLong(4, teacherId);
            if (ps.executeUpdate() == 0) {
                throw com.zhixing.smartlearning.exception.ApiException.notCourseOwner();
            }
        }
    }

    /** 课程是否已有学生选课（删除前的前置校验）。 */
    public static int countEnrollments(Connection connection, long courseId) throws SQLException {
        return countByCourse(connection, "SELECT COUNT(*) FROM course_enrollments WHERE course_id = ?",
                courseId);
    }

    /** 课程是否已有学习记录（删除前的前置校验，保护历史学习数据）。 */
    public static int countLearningProgress(Connection connection, long courseId) throws SQLException {
        return countByCourse(connection,
                "SELECT COUNT(*) FROM learning_progress WHERE course_id = ?", courseId);
    }

    private static int countByCourse(Connection connection, String sql, long courseId)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** 课程托管视频的磁盘路径（删课前收集，事务提交后再删文件）。 */
    public static List<String> listVideoStoragePaths(Connection connection, long courseId)
            throws SQLException {
        List<String> paths = new ArrayList<>();
        String sql = "SELECT storage_path FROM videos WHERE course_id = ? AND storage_path IS NOT NULL";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    paths.add(rs.getString(1));
                }
            }
        }
        return paths;
    }

    /** 课程资料的磁盘文件标识（id + 扩展名）。 */
    public static List<String[]> listResourceFiles(Connection connection, long courseId)
            throws SQLException {
        List<String[]> files = new ArrayList<>();
        String sql = "SELECT id, file_type FROM course_resources WHERE course_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    files.add(new String[]{String.valueOf(rs.getLong(1)), rs.getString(2)});
                }
            }
        }
        return files;
    }

    /** 物理删除课程（外键级联清理章节/课时/资料/讨论/考试等），调用方须先做数据保护校验。 */
    public static boolean deleteCourse(Connection connection, long courseId, long teacherId)
            throws SQLException {
        String sql = "DELETE FROM courses WHERE id = ? AND teacher_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            ps.setLong(2, teacherId);
            return ps.executeUpdate() > 0;
        }
    }

    public static List<TeacherCourseRow> listCoursesByTeacher(Connection connection, long teacherId)            throws SQLException {
        String sql = "SELECT " + COURSE_COLUMNS_BASE
                + ", (SELECT COUNT(*) FROM course_enrollments ce WHERE ce.course_id = c.id) "
                + "AS student_count "
                + "FROM courses c JOIN users u ON u.id = c.teacher_id "
                + "LEFT JOIN course_categories cc ON cc.id = c.category_id "
                + "WHERE c.teacher_id = ? ORDER BY (c.status = 'draft') ASC, c.updated_at DESC, c.id DESC";
        List<TeacherCourseRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new TeacherCourseRow(mapCourse(rs), rs.getInt("student_count")));
                }
            }
        }
        return result;
    }

    public static Long findCategoryIdByName(Connection connection, String name) throws SQLException {
        if (name == null || name.isBlank()) {
            return null;
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id FROM course_categories WHERE name = ?")) {
            ps.setString(1, name.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    public static int countCourseEnrollments(Connection connection, long courseId)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM course_enrollments WHERE course_id = ?")) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    // ------------------------------------------------------------------
    // 教师端章节 / 课时 / 资料
    // ------------------------------------------------------------------
    public static List<TeacherChapterRow> listTeacherChapters(Connection connection, long courseId)
            throws SQLException {
        String sql = "SELECT id, course_id, title, sort_order FROM course_chapters "
                + "WHERE course_id = ? ORDER BY sort_order, id";
        List<TeacherChapterRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new TeacherChapterRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getString("title"), rs.getInt("sort_order")));
                }
            }
        }
        return result;
    }

    public static List<TeacherLessonRow> listTeacherLessons(Connection connection, long courseId)
            throws SQLException {
        String sql = "SELECT id, course_id, chapter_id, title, video_url, duration_seconds, "
                + "description, sort_order FROM course_lessons "
                + "WHERE course_id = ? ORDER BY chapter_id, sort_order, id";
        List<TeacherLessonRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new TeacherLessonRow(rs.getLong("id"), rs.getLong("course_id"),
                            rs.getLong("chapter_id"), rs.getString("title"),
                            rs.getString("video_url"), rs.getInt("duration_seconds"),
                            rs.getString("description"), rs.getInt("sort_order")));
                }
            }
        }
        return result;
    }

    public static List<TeacherResourceRow> listTeacherResources(Connection connection,
                                                                long courseId)
            throws SQLException {
        String sql = "SELECT id, course_id, lesson_id, title, file_url, file_type, size_bytes "
                + "FROM course_resources WHERE course_id = ? AND withdrawn = FALSE ORDER BY id";
        List<TeacherResourceRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long lessonId = rs.getLong("lesson_id");
                    Long lesson = rs.wasNull() ? null : lessonId;
                    result.add(new TeacherResourceRow(rs.getLong("id"), rs.getLong("course_id"),
                            lesson, rs.getString("title"), rs.getString("file_url"),
                            rs.getString("file_type"), rs.getLong("size_bytes")));
                }
            }
        }
        return result;
    }

    /** 资料文件下载所需行数据。 */
    public record ResourceFileRow(long id, long courseId, Long lessonId, String title,
                                  String fileUrl, String fileType, long sizeBytes,
                                  boolean withdrawn) {
    }

    public static ResourceFileRow findResourceFile(Connection connection, long resourceId)
            throws SQLException {
        String sql = "SELECT id, course_id, lesson_id, title, file_url, file_type, size_bytes, "
                + "withdrawn FROM course_resources WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, resourceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                long lessonId = rs.getLong("lesson_id");
                Long lesson = rs.wasNull() ? null : lessonId;
                return new ResourceFileRow(rs.getLong("id"), rs.getLong("course_id"), lesson,
                        rs.getString("title"), rs.getString("file_url"), rs.getString("file_type"),
                        rs.getLong("size_bytes"), rs.getBoolean("withdrawn"));
            }
        }
    }

    public static void updateResourceFileUrl(Connection connection, long resourceId,
                                             String fileUrl) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE course_resources SET file_url = ?, updated_at = ? WHERE id = ?")) {
            ps.setString(1, fileUrl);
            ps.setObject(2, TimeUtil.utcNow());
            ps.setLong(3, resourceId);
            ps.executeUpdate();
        }
    }

    public static void updateChapterTitle(Connection connection, long chapterId, String title)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE course_chapters SET title = ?, updated_at = ? WHERE id = ?")) {
            ps.setString(1, title);
            ps.setObject(2, TimeUtil.utcNow());
            ps.setLong(3, chapterId);
            ps.executeUpdate();
        }
    }

    public static void deleteChapter(Connection connection, long chapterId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE r FROM course_resources r JOIN course_lessons l ON r.lesson_id = l.id "
                        + "WHERE l.chapter_id = ?")) {
            ps.setLong(1, chapterId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM course_chapters WHERE id = ?")) {
            ps.setLong(1, chapterId);
            ps.executeUpdate();
        }
    }

    public static void updateLesson(Connection connection, long lessonId, String title,
                                    int durationSeconds, String description) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE course_lessons SET title = ?, duration_seconds = ?, description = ?, "
                        + "updated_at = ? WHERE id = ?")) {
            ps.setString(1, title);
            ps.setInt(2, durationSeconds);
            ps.setString(3, description);
            ps.setObject(4, TimeUtil.utcNow());
            ps.setLong(5, lessonId);
            ps.executeUpdate();
        }
    }

    public static void deleteLesson(Connection connection, long lessonId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM course_resources WHERE lesson_id = ?")) {
            ps.setLong(1, lessonId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM course_lessons WHERE id = ?")) {
            ps.setLong(1, lessonId);
            ps.executeUpdate();
        }
    }

    /** 章节 / 课时与相邻项交换 sort_order（scopeColumn 在章节为 course_id，在课时为 chapter_id）。 */
    private static void swapSortOrder(Connection connection, String table, String scopeColumn,
                                      long scopeId, long itemId, String direction)
            throws SQLException {
        boolean up = "up".equalsIgnoreCase(direction);
        if (!up && !"down".equalsIgnoreCase(direction)) {
            throw com.zhixing.smartlearning.exception.ApiException.validation("移动方向不合法");
        }
        long currentSort;
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT sort_order FROM " + table + " WHERE id = ?")) {
            ps.setLong(1, itemId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw com.zhixing.smartlearning.exception.ApiException.notFound();
                }
                currentSort = rs.getLong(1);
            }
        }
        String neighborSql = "SELECT id, sort_order FROM " + table + " WHERE " + scopeColumn
                + " = ? AND sort_order " + (up ? "< ? ORDER BY sort_order DESC, id DESC"
                : "> ? ORDER BY sort_order ASC, id ASC") + " LIMIT 1";
        long neighborId;
        long neighborSort;
        try (PreparedStatement ps = connection.prepareStatement(neighborSql)) {
            ps.setLong(1, scopeId);
            ps.setLong(2, currentSort);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return;
                }
                neighborId = rs.getLong(1);
                neighborSort = rs.getLong(2);
            }
        }
        String setSort = "UPDATE " + table + " SET sort_order = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(setSort)) {
            ps.setLong(1, -(1000000L + itemId));
            ps.setLong(2, itemId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(setSort)) {
            ps.setLong(1, currentSort);
            ps.setLong(2, neighborId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(setSort)) {
            ps.setLong(1, neighborSort);
            ps.setLong(2, itemId);
            ps.executeUpdate();
        }
    }

    public static void moveChapter(Connection connection, long courseId, long chapterId,
                                   String direction) throws SQLException {
        swapSortOrder(connection, "course_chapters", "course_id", courseId, chapterId, direction);
    }

    public static void moveLesson(Connection connection, long chapterId, long lessonId,
                                  String direction) throws SQLException {
        swapSortOrder(connection, "course_lessons", "chapter_id", chapterId, lessonId, direction);
    }

    public static long insertChapter(Connection connection, long courseId, long teacherId,
                                     String title, int sortOrder) throws SQLException {
        requireCourseOwner(connection, courseId, teacherId);
        String sql = "INSERT INTO course_chapters (course_id, title, sort_order, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, courseId);
            ps.setString(2, title);
            ps.setInt(3, sortOrder);
            ps.setObject(4, now);
            ps.setObject(5, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public static long insertLesson(Connection connection, long chapterId, String title,
                                    String videoUrl, int durationSeconds, String description,
                                    int sortOrder) throws SQLException {
        String courseSql = "SELECT course_id FROM course_chapters WHERE id = ?";
        long courseId;
        try (PreparedStatement ps = connection.prepareStatement(courseSql)) {
            ps.setLong(1, chapterId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw com.zhixing.smartlearning.exception.ApiException.notFound();
                }
                courseId = rs.getLong(1);
            }
        }
        String sql = "INSERT INTO course_lessons (chapter_id, course_id, title, video_url, "
                + "duration_seconds, description, sort_order, is_preview, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, FALSE, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, chapterId);
            ps.setLong(2, courseId);
            ps.setString(3, title);
            ps.setString(4, videoUrl);
            ps.setInt(5, durationSeconds);
            ps.setString(6, description);
            ps.setInt(7, sortOrder);
            ps.setObject(8, now);
            ps.setObject(9, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public static long insertResource(Connection connection, long courseId, Long lessonId,
                                      String title, String fileUrl, String fileType,
                                      long sizeBytes, boolean required) throws SQLException {
        String sql = "INSERT INTO course_resources (course_id, lesson_id, title, file_url, file_type, "
                + "size_bytes, required, withdrawn, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, FALSE, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (PreparedStatement ps = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, courseId);
            if (lessonId == null) {
                ps.setNull(2, java.sql.Types.BIGINT);
            } else {
                ps.setLong(2, lessonId);
            }
            ps.setString(3, title);
            ps.setString(4, fileUrl);
            ps.setString(5, fileType);
            ps.setLong(6, sizeBytes);
            ps.setBoolean(7, required);
            ps.setObject(8, now);
            ps.setObject(9, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public static void requireCourseOwner(Connection connection, long courseId, long teacherId)
            throws SQLException {
        String sql = "SELECT 1 FROM courses WHERE id = ? AND teacher_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            ps.setLong(2, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw com.zhixing.smartlearning.exception.ApiException.notCourseOwner();
                }
            }
        }
    }

    public static boolean isLessonInCourse(Connection connection, long lessonId, long courseId)
            throws SQLException {
        String sql = "SELECT 1 FROM course_lessons WHERE id = ? AND course_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, lessonId);
            ps.setLong(2, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public static boolean courseExists(Connection connection, long courseId) throws SQLException {
        String sql = "SELECT 1 FROM courses WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 同一教师下课程标题唯一（uq_courses_teacher_title），建课前先查重以便返回可读提示。 */
    public static boolean titleTakenByTeacher(Connection connection, long teacherId, String title,
                                              Long excludeCourseId) throws SQLException {
        String sql = "SELECT 1 FROM courses WHERE teacher_id = ? AND title = ?"
                + (excludeCourseId == null ? "" : " AND id <> ?") + " LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, teacherId);
            ps.setString(2, title);
            if (excludeCourseId != null) {
                ps.setLong(3, excludeCourseId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }
}


