package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.dao.EmailVerificationDao;
import com.zhixing.smartlearning.dao.UserDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.exception.SmtpException;
import com.zhixing.smartlearning.model.EmailVerificationCode;
import com.zhixing.smartlearning.model.User;
import com.zhixing.smartlearning.security.OtpService;
import com.zhixing.smartlearning.util.TimeUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 邮箱验证码业务：生成、发送、校验与消费。
 *
 * <p>安全要点与原后端一致：6 位安全随机数、只存 HMAC 摘要、5 分钟有效、
 * 60 秒重发间隔、单码最多失败 5 次、失败次数独立提交、
 * 原子 UPDATE 防止并发重复消费、邮箱与 IP 双维度限流。</p>
 */
public class VerificationService {

    private static final ConcurrentHashMap<String, ReentrantLock> LOCKS = new ConcurrentHashMap<>();

    private final EmailService emailService;

    public VerificationService(EmailService emailService) {
        this.emailService = emailService;
    }

    public void sendCode(String email, String purpose, String ipAddress) {
        AppConfig config = AppConfig.get();
        LocalDateTime now = TimeUtil.utcNow();
        LocalDateTime expiresAt = now.plusSeconds(config.otpExpireSeconds());

        ReentrantLock lock = LOCKS.computeIfAbsent(email + ":" + purpose, key -> new ReentrantLock());
        lock.lock();
        try {
            String rawCode = OtpService.generateCode();
            String codeHash = OtpService.hashCode(rawCode);
            LocalDateTime since = now.minusHours(24);

            Long codeId = Tx.inTransaction(connection -> {
                EmailVerificationCode latest = EmailVerificationDao.findLatest(connection, email, purpose);
                if (latest != null && Duration.between(latest.createdAt(), now).getSeconds()
                        < config.otpResendIntervalSeconds()) {
                    throw ApiException.resendTooSoon();
                }
                if (ipAddress != null
                        && EmailVerificationDao.countByIpSince(connection, ipAddress, since)
                        >= config.ipDailyLimit()) {
                    throw ApiException.rateLimited();
                }
                if (EmailVerificationDao.countSentByEmailSince(connection, email, since)
                        >= config.emailDailyLimit()) {
                    throw ApiException.rateLimited();
                }
                boolean eligible = isEligible(connection, email, purpose);
                long id = EmailVerificationDao.insert(connection, email, codeHash, purpose,
                        eligible ? "pending" : "skipped", expiresAt, ipAddress, now);
                return eligible ? id : null;
            });

            if (codeId == null) {
                return; // 不符合发送条件：统一返回成功但真实不发送
            }

            try {
                emailService.sendVerificationCode(email, rawCode, purpose);
            } catch (RuntimeException e) {
                markFailed(codeId);
                throw ApiException.smtpFailed();
            }

            Tx.inTransaction(connection -> {
                EmailVerificationDao.markStatus(connection, codeId, "sent");
                EmailVerificationDao.invalidatePrevious(connection, email, purpose, codeId, now);
                return null;
            });
        } finally {
            lock.unlock();
        }
    }

    /**
     * 在调用方事务中消费验证码。
     *
     * <p>验证码错误时，失败次数通过独立事务立即提交，不会因业务事务回滚而丢失。</p>
     */
    public void consumeCode(Connection connection, String email, String purpose, String rawCode) {
        AppConfig config = AppConfig.get();
        LocalDateTime now = TimeUtil.utcNow();
        String codeHash = OtpService.hashCode(rawCode);
        try {
            EmailVerificationCode code = EmailVerificationDao.findByHash(
                    connection, email, purpose, codeHash);
            if (code == null) {
                if (EmailVerificationDao.findByHashAnyPurpose(connection, email, codeHash) != null) {
                    throw ApiException.codePurposeMismatch();
                }
                EmailVerificationCode active = EmailVerificationDao.findActive(
                        connection, email, purpose);
                if (active != null) {
                    if (active.failedAttempts() >= config.otpMaxAttempts()) {
                        throw ApiException.attemptsExceeded();
                    }
                    incrementFailedAttemptsSeparately(active.id());
                }
                throw ApiException.invalidCode();
            }
            if (!"sent".equals(code.status())) {
                throw ApiException.invalidCode();
            }
            if (code.consumedAt() != null) {
                throw ApiException.codeAlreadyUsed();
            }
            if (code.expiresAt().isBefore(now)) {
                throw ApiException.codeExpired();
            }
            if (code.failedAttempts() >= config.otpMaxAttempts()) {
                throw ApiException.attemptsExceeded();
            }
            if (!EmailVerificationDao.atomicConsume(connection, code.id(), now)) {
                throw ApiException.codeAlreadyUsed();
            }
        } catch (SQLException e) {
            throw ApiException.internal();
        }
    }

    /** 注册 / 登录 / 重置密码三种用途的前置条件。 */
    public static boolean isEligible(Connection connection, String email, String purpose)
            throws SQLException {
        User user = UserDao.findByEmail(connection, email);
        return switch (purpose) {
            case "register" -> user == null;
            case "login" -> user != null && user.emailVerifiedAt() != null && user.active();
            case "reset_password" -> user != null;
            default -> false;
        };
    }

    private void incrementFailedAttemptsSeparately(long codeId) {
        Tx.inTransaction(connection -> {
            EmailVerificationDao.incrementFailedAttempts(connection, codeId);
            return null;
        });
    }

    private void markFailed(long codeId) {
        try {
            Tx.inTransaction(connection -> {
                EmailVerificationDao.markStatus(connection, codeId, "failed");
                return null;
            });
        } catch (RuntimeException ignored) {
            // 标记失败状态异常不覆盖原始邮件错误
        }
    }
}
