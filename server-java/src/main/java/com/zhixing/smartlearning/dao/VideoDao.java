package com.zhixing.smartlearning.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 视频资源 DAO：托管视频元数据（文件本体保存在服务器磁盘目录，不进数据库）。
 *
 * <p>状态约定：ok=正常可播 / transcoding=转码中（预留） / invalid=失效（已删除或文件丢失）。
 * 每个课时最多绑定一个托管视频（uq_videos_lesson），未绑定的课时回退使用原 video_url 外链。</p>
 */
public final class VideoDao {

    private VideoDao() {
    }

    public record VideoRow(long id, long lessonId, long courseId, String originalName,
                           String storagePath, long fileSize, Integer durationSeconds,
                           String md5Hash, String status, long uploadedBy,
                           LocalDateTime createdAt) {
    }

    private static final String COLUMNS = "id, lesson_id, course_id, original_name, storage_path, "
            + "file_size, duration_seconds, md5_hash, status, uploaded_by, created_at FROM videos ";

    public static long insert(Connection connection, long lessonId, long courseId,
                              String originalName, String storagePath, long fileSize,
                              Integer durationSeconds, String md5Hash, long uploadedBy)
            throws SQLException {
        String sql = "INSERT INTO videos (lesson_id, course_id, original_name, storage_path, "
                + "file_size, duration_seconds, md5_hash, status, uploaded_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, 'ok', ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, lessonId);
            ps.setLong(2, courseId);
            ps.setString(3, originalName);
            ps.setString(4, storagePath);
            ps.setLong(5, fileSize);
            if (durationSeconds == null) {
                ps.setNull(6, java.sql.Types.INTEGER);
            } else {
                ps.setInt(6, durationSeconds);
            }
            ps.setString(7, md5Hash);
            ps.setLong(8, uploadedBy);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public static VideoRow findById(Connection connection, long videoId) throws SQLException {
        String sql = "SELECT " + COLUMNS + "WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, videoId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public static VideoRow findByLesson(Connection connection, long lessonId) throws SQLException {
        String sql = "SELECT " + COLUMNS + "WHERE lesson_id = ? AND status = 'ok' LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, lessonId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    /** 课程内的重复文件检测：同课程同 MD5 的视频已存在则拒绝重复上传。 */
    public static VideoRow findByMd5(Connection connection, long courseId, String md5Hash)
            throws SQLException {
        String sql = "SELECT " + COLUMNS + "WHERE course_id = ? AND md5_hash = ? "
                + "AND status = 'ok' LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            ps.setString(2, md5Hash);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public static List<VideoRow> listByCourse(Connection connection, long courseId)
            throws SQLException {
        String sql = "SELECT " + COLUMNS + "WHERE course_id = ? ORDER BY id DESC";
        List<VideoRow> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, courseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
            }
        }
        return result;
    }

    /** 删除：标记失效（保留记录便于审计），文件本体由服务层删除。 */
    public static boolean markInvalid(Connection connection, long videoId) throws SQLException {
        String sql = "UPDATE videos SET status = 'invalid' WHERE id = ? AND status = 'ok'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, videoId);
            return ps.executeUpdate() > 0;
        }
    }

    public static void updateDuration(Connection connection, long videoId, int durationSeconds)
            throws SQLException {
        String sql = "UPDATE videos SET duration_seconds = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, durationSeconds);
            ps.setLong(2, videoId);
            ps.executeUpdate();
        }
    }

    /**
     * 把托管视频回写到课时：学生端课时详情靠 course_lessons.video_url 找到播放地址。
     * durationSeconds > 0 时才覆盖课时时长，避免用 0 冲掉教师填写的时长。
     */
    public static void bindLessonVideo(Connection connection, long lessonId, String videoUrl,
                                       int durationSeconds) throws SQLException {
        String sql = "UPDATE course_lessons SET video_url = ?, "
                + "duration_seconds = CASE WHEN ? > 0 THEN ? ELSE duration_seconds END, "
                + "updated_at = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, videoUrl);
            ps.setInt(2, durationSeconds);
            ps.setInt(3, durationSeconds);
            ps.setObject(4, com.zhixing.smartlearning.util.TimeUtil.utcNow());
            ps.setLong(5, lessonId);
            ps.executeUpdate();
        }
    }

    private static VideoRow mapRow(ResultSet rs) throws SQLException {
        Timestamp created = rs.getTimestamp("created_at");
        int duration = rs.getInt("duration_seconds");
        boolean durationNull = rs.wasNull();
        return new VideoRow(rs.getLong("id"), rs.getLong("lesson_id"), rs.getLong("course_id"),
                rs.getString("original_name"), rs.getString("storage_path"),
                rs.getLong("file_size"), durationNull ? null : duration,
                rs.getString("md5_hash"), rs.getString("status"), rs.getLong("uploaded_by"),
                created == null ? null : created.toLocalDateTime());
    }
}
