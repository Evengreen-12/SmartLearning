package com.zhixing.smartlearning.dao;

import com.zhixing.smartlearning.model.AuthSession;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;

/**
 * auth_sessions 表数据访问。
 *
 * <p>Refresh Token 轮换使用行锁（SELECT ... FOR UPDATE）与条件更新，
 * 保证并发刷新时同一个 Refresh Token 只会成功一次。</p>
 */
public final class AuthSessionDao {

    private static final String COLUMNS = "id, user_id, family_id, refresh_token_hash, "
            + "expires_at, revoked_at, created_at";

    private AuthSessionDao() {
    }

    public static long insert(Connection connection, long userId, String familyId,
                              String refreshTokenHash, LocalDateTime expiresAt,
                              LocalDateTime now) throws SQLException {
        String sql = "INSERT INTO auth_sessions "
                + "(user_id, family_id, refresh_token_hash, expires_at, revoked_at, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, NULL, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, userId);
            ps.setString(2, familyId);
            ps.setString(3, refreshTokenHash);
            ps.setObject(4, expiresAt);
            ps.setObject(5, now);
            ps.setObject(6, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("未获取到会话主键");
                }
                return keys.getLong(1);
            }
        }
    }

    public static AuthSession findByTokenHash(Connection connection, String refreshTokenHash)
            throws SQLException {
        return queryOne(connection, "SELECT " + COLUMNS + " FROM auth_sessions "
                + "WHERE refresh_token_hash = ?", refreshTokenHash);
    }

    public static AuthSession findByTokenHashForUpdate(Connection connection, String refreshTokenHash)
            throws SQLException {
        return queryOne(connection, "SELECT " + COLUMNS + " FROM auth_sessions "
                + "WHERE refresh_token_hash = ? FOR UPDATE", refreshTokenHash);
    }

    public static AuthSession findById(Connection connection, long id) throws SQLException {
        return queryOne(connection, "SELECT " + COLUMNS + " FROM auth_sessions WHERE id = ?", id);
    }

    /** 原子撤销：仅当尚未撤销时生效，返回是否撤销成功。 */
    public static boolean revoke(Connection connection, long id, LocalDateTime now)
            throws SQLException {
        String sql = "UPDATE auth_sessions SET revoked_at = ?, updated_at = ? "
                + "WHERE id = ? AND revoked_at IS NULL";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, now);
            ps.setObject(2, now);
            ps.setLong(3, id);
            return ps.executeUpdate() == 1;
        }
    }

    public static void revokeFamily(Connection connection, String familyId, LocalDateTime now)
            throws SQLException {
        String sql = "UPDATE auth_sessions SET revoked_at = ?, updated_at = ? "
                + "WHERE family_id = ? AND revoked_at IS NULL";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, now);
            ps.setObject(2, now);
            ps.setString(3, familyId);
            ps.executeUpdate();
        }
    }

    public static void revokeAllForUser(Connection connection, long userId, LocalDateTime now)
            throws SQLException {
        String sql = "UPDATE auth_sessions SET revoked_at = ?, updated_at = ? "
                + "WHERE user_id = ? AND revoked_at IS NULL";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, now);
            ps.setObject(2, now);
            ps.setLong(3, userId);
            ps.executeUpdate();
        }
    }

    public static boolean isActive(Connection connection, long sessionId, LocalDateTime now)
            throws SQLException {
        AuthSession session = findById(connection, sessionId);
        return session != null && session.revokedAt() == null
                && session.expiresAt().isAfter(now);
    }

    // ------------------------------------------------------------------
    private static AuthSession queryOne(Connection connection, String sql, Object parameter)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, parameter);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return map(rs);
            }
        }
    }

    private static AuthSession map(ResultSet rs) throws SQLException {
        return new AuthSession(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getString("family_id"),
                rs.getString("refresh_token_hash"),
                rs.getObject("expires_at", LocalDateTime.class),
                rs.getObject("revoked_at", LocalDateTime.class),
                rs.getObject("created_at", LocalDateTime.class));
    }
}
