package com.zhixing.smartlearning.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 知识点 / 总结缓存 与 视频字幕分片 DAO。
 *
 * <p>缓存目的：章节总结、视频时间段知识点只调用大模型一次，后续命中缓存，
 * 降低上游调用成本与响应延迟。分片由视频上传后异步生成（按固定间隔切时间戳）。</p>
 */
public final class AiKnowledgeDao {

    private AiKnowledgeDao() {
    }

    public static final String KIND_CHAPTER_SUMMARY = "chapter_summary";
    public static final String KIND_VIDEO_KNOWLEDGE = "video_knowledge";

    // ------------------------------------------------------------------
    // AI 缓存
    // ------------------------------------------------------------------

    public static String findCache(Connection connection, String cacheKey) throws SQLException {
        String sql = "SELECT content FROM ai_knowledge_cache WHERE cache_key = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, cacheKey);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("content") : null;
            }
        }
    }

    public static void putCache(Connection connection, String cacheKey, String kind,
                                String content) throws SQLException {
        String sql = "INSERT INTO ai_knowledge_cache (cache_key, kind, content) VALUES (?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE content = VALUES(content)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, cacheKey);
            ps.setString(2, kind);
            ps.setString(3, content);
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------------
    // 字幕分片
    // ------------------------------------------------------------------

    public record Segment(long id, int segmentIndex, int startSecond, int endSecond,
                          String content) {
    }

    /** 按视频时长生成时间戳分片（每 segmentSeconds 一段，最多 maxSegments 段）。 */
    public static void generateSegments(Connection connection, long videoId, int durationSeconds,
                                        int segmentSeconds, int maxSegments) throws SQLException {
        if (durationSeconds <= 0) {
            durationSeconds = segmentSeconds * maxSegments;
        }
        int count = Math.min(maxSegments,
                Math.max(1, (int) Math.ceil(durationSeconds / (double) segmentSeconds)));
        String sql = "INSERT IGNORE INTO video_subtitle_segments "
                + "(video_id, segment_index, start_second, end_second) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < count; i++) {
                int start = i * segmentSeconds;
                int end = Math.min(durationSeconds, start + segmentSeconds);
                ps.setLong(1, videoId);
                ps.setInt(2, i);
                ps.setInt(3, start);
                ps.setInt(4, end);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** 按播放位置匹配所在分片。 */
    public static Segment findSegmentByPosition(Connection connection, long videoId,
                                                int positionSeconds) throws SQLException {
        String sql = "SELECT id, segment_index, start_second, end_second, content "
                + "FROM video_subtitle_segments WHERE video_id = ? AND start_second <= ? "
                + "AND end_second > ? ORDER BY segment_index LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, videoId);
            ps.setInt(2, positionSeconds);
            ps.setInt(3, positionSeconds);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new Segment(rs.getLong("id"), rs.getInt("segment_index"),
                        rs.getInt("start_second"), rs.getInt("end_second"),
                        rs.getString("content"));
            }
        }
    }

    public static int countSegments(Connection connection, long videoId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM video_subtitle_segments WHERE video_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, videoId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public static List<Segment> listSegments(Connection connection, long videoId)
            throws SQLException {
        String sql = "SELECT id, segment_index, start_second, end_second, content "
                + "FROM video_subtitle_segments WHERE video_id = ? ORDER BY segment_index";
        List<Segment> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, videoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new Segment(rs.getLong("id"), rs.getInt("segment_index"),
                            rs.getInt("start_second"), rs.getInt("end_second"),
                            rs.getString("content")));
                }
            }
        }
        return result;
    }
}
