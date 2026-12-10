package com.zhixing.smartlearning.dao;

import com.zhixing.smartlearning.exception.DuplicateKeyException;
import com.zhixing.smartlearning.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;

/**
 * users 表数据访问。
 */
public final class UserDao {

    private static final String COLUMNS = "id, username, display_name, email, password_hash, role, "
            + "email_verified_at, avatar_url, is_active";

    private UserDao() {
    }

    public static User findById(Connection connection, long id) throws SQLException {
        return queryOne(connection, "SELECT " + COLUMNS + " FROM users WHERE id = ?", id);
    }

    public static User findByUsername(Connection connection, String username) throws SQLException {
        return queryOne(connection, "SELECT " + COLUMNS + " FROM users WHERE username = ?", username);
    }

    public static User findByEmail(Connection connection, String email) throws SQLException {
        return queryOne(connection, "SELECT " + COLUMNS + " FROM users WHERE email = ?", email);
    }

    /** 账号密码登录：包含 @ 视为邮箱，否则视为用户名（用户名不允许包含 @）。 */
    public static User findByIdentifier(Connection connection, String identifier) throws SQLException {
        String normalized = identifier.strip().toLowerCase();
        if (normalized.contains("@")) {
            return findByEmail(connection, normalized);
        }
        return findByUsername(connection, normalized);
    }

    public static boolean existsByUsername(Connection connection, String username) throws SQLException {
        return exists(connection, "SELECT 1 FROM users WHERE username = ? LIMIT 1", username);
    }

    public static boolean existsByEmail(Connection connection, String email) throws SQLException {
        return exists(connection, "SELECT 1 FROM users WHERE email = ? LIMIT 1", email);
    }

    /** 插入用户并返回自增主键；唯一约束冲突抛出 DuplicateKeyException。 */
    public static long insert(Connection connection,
                              String username,
                              String displayName,
                              String email,
                              String passwordHash,
                              String role,
                              LocalDateTime emailVerifiedAt,
                              LocalDateTime now) throws SQLException {
        String sql = "INSERT INTO users "
                + "(username, display_name, email, password_hash, role, email_verified_at, "
                + "avatar_url, is_active, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, displayName);
            ps.setString(3, email);
            ps.setString(4, passwordHash);
            ps.setString(5, role);
            ps.setObject(6, emailVerifiedAt);
            ps.setString(7, null);
            ps.setBoolean(8, true);
            ps.setObject(9, now);
            ps.setObject(10, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("未获取到用户主键");
                }
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            if (isDuplicateKey(e)) {
                throw new DuplicateKeyException(e);
            }
            throw e;
        }
    }

    public static void updatePassword(Connection connection, long userId, String passwordHash,
                                      LocalDateTime now) throws SQLException {
        String sql = "UPDATE users SET password_hash = ?, updated_at = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setObject(2, now);
            ps.setLong(3, userId);
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------------
    private static User queryOne(Connection connection, String sql, Object parameter)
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

    private static boolean exists(Connection connection, String sql, String parameter)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, parameter);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static User map(ResultSet rs) throws SQLException {
        return new User(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("display_name"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("role"),
                rs.getObject("email_verified_at", LocalDateTime.class),
                rs.getString("avatar_url"),
                rs.getBoolean("is_active"));
    }

    private static boolean isDuplicateKey(SQLException e) {
        String state = e.getSQLState();
        return state != null && state.startsWith("23");
    }
}
