package com.zhixing.smartlearning.model;

import java.time.LocalDateTime;

/**
 * 邮箱验证码记录。仅保存 HMAC-SHA256 摘要，不保存明文。
 *
 * <p>status 取值：pending / sent / skipped / failed，只有 sent 可被消费。</p>
 */
public record EmailVerificationCode(
        long id,
        String email,
        String codeHash,
        String purpose,
        String status,
        LocalDateTime expiresAt,
        LocalDateTime consumedAt,
        int failedAttempts,
        String ipAddress,
        LocalDateTime createdAt) {
}
