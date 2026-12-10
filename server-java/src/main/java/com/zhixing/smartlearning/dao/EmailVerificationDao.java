package com.zhixing.smartlearning.dao;

import com.zhixing.smartlearning.model.EmailVerificationCode;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;

/**
 * email_verification_codes 表数据访问。
 *
 * <p>关键并发安全点：{@link #atomicConsume} 使用
 * {@code UPDATE ... WHERE consumed_at IS NULL} + rowcount 判断，
 * 保证同一个验证码不会被并发重复消费。</p>
 */
public final class EmailVerificationDao {

    private static final String COLUMNS = "id, email, code_hash, purpose, status, expires_at, "
            + "consumed_at, failed_attempts, ip_address, created_at";

    private EmailVerificationDao() {
    }

    public static long insert(Connection connection,
                              String email,
                              String codeHash,
                              String purpose,
                              String status,
                              LocalDateTime expiresAt,
                              String ipAddress,
                              LocalDateTime createdAt) throws SQLException {
        String sql = "INSERT INTO email_verification_codes "
                + "(email, code_hash, purpose, status, expires_at, consumed_at, failed_attempts, "
                + "ip_address, created_at) VALUES (?, ?, ?, ?, ?, NULL, 0, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, email);
            ps.setString(2, codeHash);
            ps.setString(3, purpose);
            ps.setString(4, status);
            ps.setObject(5, expiresAt);
            ps.setString(6, ipAddress);
            ps.setObject(7, createdAt);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("未获取到验证码主键");
                }
                return keys.getLong(1);
            }
        }
    }

    /** 最近一次发送尝试（任意状态），用于重发间隔判断。 */
    public static EmailVerificationCode findLatest(Connection connection, String email,
                                                   String purpose) throws SQLException {
        return queryOne(connection, "SELECT " + COLUMNS + " FROM email_verification_codes "
                + "WHERE email = ? AND purpose = ? ORDER BY id DESC LIMIT 1", email, purpose);
    }

    /** 当前可用的已发送且未消费验证码，用于失败次数累计。 */
    public static EmailVerificationCode findActive(Connection connection, String email,
                                                   String purpose) throws SQLException {
        return queryOne(connection, "SELECT " + COLUMNS + " FROM email_verification_codes "
                + "WHERE email = ? AND purpose = ? AND status = 'sent' AND consumed_at IS NULL "
                + "ORDER BY id DESC LIMIT 1", email, purpose);
    }

    public static EmailVerificationCode findByHash(Connection connection, String email,
                                                   String purpose, String codeHash)
            throws SQLException {
        return queryOne(connection, "SELECT " + COLUMNS + " FROM email_verification_codes "
                + "WHERE email = ? AND purpose = ? AND code_hash = ? "
                + "ORDER BY id DESC LIMIT 1", email, purpose, codeHash);
    }

    public static EmailVerificationCode findByHashAnyPurpose(Connection connection, String email,
                                                             String codeHash) throws SQLException {
        return queryOne(connection, "SELECT " + COLUMNS + " FROM email_verification_codes "
                + "WHERE email = ? AND code_hash = ? ORDER BY id DESC LIMIT 1", email, codeHash);
    }

    public static void markStatus(Connection connection, long id, String status) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE email_verification_codes SET status = ? WHERE id = ?")) {
            ps.setString(1, status);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    /** 新验证码发送成功后，将旧的未消费验证码全部置为失效。 */
    public static void invalidatePrevious(Connection connection, String email, String purpose,
                                          long excludeId, LocalDateTime now) throws SQLException {
        String sql = "UPDATE email_verification_codes SET consumed_at = ? "
                + "WHERE email = ? AND purpose = ? AND consumed_at IS NULL AND id <> ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, now);
            ps.setString(2, email);
            ps.setString(3, purpose);
            ps.setLong(4, excludeId);
            ps.executeUpdate();
        }
    }

    /** 原子递增失败次数（调用方需自行提交，确保不随业务事务回滚而丢失）。 */
    public static void incrementFailedAttempts(Connection connection, long id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE email_verification_codes SET failed_attempts = failed_attempts + 1 "
                        + "WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    /** 原子消费：仅当未消费时置为已消费，返回是否成功。 */
    public static boolean atomicConsume(Connection connection, long id, LocalDateTime now)
            throws SQLException {
        String sql = "UPDATE email_verification_codes SET consumed_at = ? "
                + "WHERE id = ? AND consumed_at IS NULL";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, now);
            ps.setLong(2, id);
            return ps.executeUpdate() == 1;
        }
    }

    public static int countSentByEmailSince(Connection connection, String email,
                                            LocalDateTime since) throws SQLException {
        return count(connection, "SELECT COUNT(*) FROM email_verification_codes "
                + "WHERE email = ? AND status = 'sent' AND created_at >= ?", email, since);
    }

    public static int countByIpSince(Connection connection, String ip, LocalDateTime since)
            throws SQLException {
        return count(connection, "SELECT COUNT(*) FROM email_verification_codes "
                + "WHERE ip_address = ? AND created_at >= ?", ip, since);
    }

    // ------------------------------------------------------------------
    private static EmailVerificationCode queryOne(Connection connection, String sql,
                                                  Object... parameters) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                ps.setObject(i + 1, parameters[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return map(rs);
            }
        }
    }

    private static int count(Connection connection, String sql, Object... parameters)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                ps.setObject(i + 1, parameters[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static EmailVerificationCode map(ResultSet rs) throws SQLException {
        return new EmailVerificationCode(
                rs.getLong("id"),
                rs.getString("email"),
                rs.getString("code_hash"),
                rs.getString("purpose"),
                rs.getString("status"),
                rs.getObject("expires_at", LocalDateTime.class),
                rs.getObject("consumed_at", LocalDateTime.class),
                rs.getInt("failed_attempts"),
                rs.getString("ip_address"),
                rs.getObject("created_at", LocalDateTime.class));
    }
}
