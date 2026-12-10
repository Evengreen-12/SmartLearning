package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.dao.AuthSessionDao;
import com.zhixing.smartlearning.dao.UserDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.dto.TokenResponse;
import com.zhixing.smartlearning.dto.UserPublic;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.exception.DuplicateKeyException;
import com.zhixing.smartlearning.model.AuthSession;
import com.zhixing.smartlearning.model.User;
import com.zhixing.smartlearning.security.PasswordHasher;
import com.zhixing.smartlearning.security.TokenHash;
import com.zhixing.smartlearning.security.TokenService;
import com.zhixing.smartlearning.util.TimeUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 认证业务：注册、两种登录、刷新、登出、重置密码。
 *
 * <p>角色一律以数据库为准；密码登录失败统一返回 40101，不泄露账号是否存在。</p>
 */
public class AuthService {

    private final VerificationService verificationService;

    public AuthService(VerificationService verificationService) {
        this.verificationService = verificationService;
    }

    // ------------------------------------------------------------------
    // 注册
    // ------------------------------------------------------------------
    public UserPublic register(String username, String displayName, String email,
                               String code, String password, String role) {
        if (Tx.query(connection -> UserDao.existsByUsername(connection, username))) {
            throw ApiException.usernameTaken();
        }
        if (Tx.query(connection -> UserDao.existsByEmail(connection, email))) {
            throw ApiException.emailTaken();
        }

        String passwordHash = PasswordHasher.hash(password);
        LocalDateTime now = TimeUtil.utcNow();
        try {
            long userId = Tx.inTransaction(connection -> {
                verificationService.consumeCode(connection, email, "register", code);
                return UserDao.insert(connection, username, displayName, email,
                        passwordHash, role, now, now);
            });
            return new UserPublic(userId, username, displayName, email, role, null);
        } catch (DuplicateKeyException e) {
            // 并发注册同一用户名 / 邮箱：以数据库唯一约束为准
            if (Tx.query(connection -> UserDao.existsByUsername(connection, username))) {
                throw ApiException.usernameTaken();
            }
            throw ApiException.emailTaken();
        }
    }

    // ------------------------------------------------------------------
    // 账号密码登录
    // ------------------------------------------------------------------
    public TokenResponse loginPassword(String identifier, String rawPassword) {
        User user = Tx.query(connection -> UserDao.findByIdentifier(connection, identifier));
        if (user == null || !user.active()
                || !PasswordHasher.verify(rawPassword, user.passwordHash())) {
            throw ApiException.invalidCredentials();
        }
        return issueTokens(user, null);
    }

    // ------------------------------------------------------------------
    // 邮箱验证码登录
    // ------------------------------------------------------------------
    public TokenResponse loginEmailCode(String email, String code) {
        return Tx.inTransaction(connection -> {
            verificationService.consumeCode(connection, email, "login", code);
            User user = queryUserByEmail(connection, email);
            if (user == null) {
                throw ApiException.invalidCredentials();
            }
            if (user.emailVerifiedAt() == null) {
                throw ApiException.emailNotVerified();
            }
            if (!user.active()) {
                throw ApiException.accountDisabled();
            }
            return issueTokens(connection, user, null);
        });
    }

    // ------------------------------------------------------------------
    // 刷新令牌（轮换 + 重用检测）
    // ------------------------------------------------------------------
    public TokenResponse refresh(String refreshToken) {
        String tokenHash = TokenHash.sha256Hex(refreshToken);
        return Tx.inTransaction(connection -> {
            AuthSession session = querySessionForUpdate(connection, tokenHash);
            if (session == null) {
                throw ApiException.invalidToken();
            }
            LocalDateTime now = TimeUtil.utcNow();
            if (session.revokedAt() != null) {
                // 旧令牌被重用：撤销整个令牌族
                AuthSessionDao.revokeFamily(connection, session.familyId(), now);
                throw ApiException.refreshReused();
            }
            if (!session.expiresAt().isAfter(now)) {
                throw ApiException.tokenExpired();
            }
            User user = queryUserById(connection, session.userId());
            if (user == null) {
                throw ApiException.invalidToken();
            }
            if (!user.active()) {
                throw ApiException.accountDisabled();
            }
            if (!AuthSessionDao.revoke(connection, session.id(), now)) {
                // 并发刷新：另一请求已消费该令牌
                AuthSessionDao.revokeFamily(connection, session.familyId(), now);
                throw ApiException.refreshReused();
            }
            return issueTokens(connection, user, session.familyId());
        });
    }

    // ------------------------------------------------------------------
    // 退出登录
    // ------------------------------------------------------------------
    public void logout(long sessionId) {
        LocalDateTime now = TimeUtil.utcNow();
        Tx.inTransaction(connection -> {
            AuthSessionDao.revoke(connection, sessionId, now);
            return null;
        });
    }

    // ------------------------------------------------------------------
    // 重置密码
    // ------------------------------------------------------------------
    public void resetPassword(String email, String code, String newPassword) {
        String passwordHash = PasswordHasher.hash(newPassword);
        Tx.inTransaction(connection -> {
            verificationService.consumeCode(connection, email, "reset_password", code);
            User user = queryUserByEmail(connection, email);
            if (user == null) {
                throw ApiException.invalidCredentials();
            }
            LocalDateTime now = TimeUtil.utcNow();
            UserDao.updatePassword(connection, user.id(), passwordHash, now);
            AuthSessionDao.revokeAllForUser(connection, user.id(), now);
            return null;
        });
    }

    // ------------------------------------------------------------------
    // 令牌签发
    // ------------------------------------------------------------------
    private TokenResponse issueTokens(User user, String familyId) {
        return Tx.inTransaction(connection -> issueTokens(connection, user, familyId));
    }

    private TokenResponse issueTokens(Connection connection, User user, String familyId) {
        AppConfig config = AppConfig.get();
        LocalDateTime now = TimeUtil.utcNow();
        String refreshToken = TokenHash.generateRefreshToken();
        String refreshTokenHash = TokenHash.sha256Hex(refreshToken);
        String family = familyId == null ? UUID.randomUUID().toString() : familyId;

        try {
            long sessionId = AuthSessionDao.insert(connection, user.id(), family,
                    refreshTokenHash, now.plusDays(config.refreshTokenExpireDays()), now);
            String accessToken = TokenService.createAccessToken(user.id(), sessionId);
            return new TokenResponse(accessToken, refreshToken, "bearer",
                    config.accessTokenExpireMinutes() * 60, UserPublic.from(user));
        } catch (SQLException e) {
            throw ApiException.internal();
        }
    }

    // ------------------------------------------------------------------
    private static User queryUserByEmail(Connection connection, String email) {
        try {
            return UserDao.findByEmail(connection, email);
        } catch (SQLException e) {
            throw ApiException.internal();
        }
    }

    private static User queryUserById(Connection connection, long id) {
        try {
            return UserDao.findById(connection, id);
        } catch (SQLException e) {
            throw ApiException.internal();
        }
    }

    private static AuthSession querySessionForUpdate(Connection connection, String tokenHash) {
        try {
            return AuthSessionDao.findByTokenHashForUpdate(connection, tokenHash);
        } catch (SQLException e) {
            throw ApiException.internal();
        }
    }
}
