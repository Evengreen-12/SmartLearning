package com.zhixing.smartlearning.model;

import java.time.LocalDateTime;

/**
 * 登录会话，用于管理 Refresh Token 轮换与撤销。
 *
 * <p>family_id 标识一次登录产生的令牌族，检测到旧令牌重用时撤销整个族。</p>
 */
public record AuthSession(
        long id,
        long userId,
        String familyId,
        String refreshTokenHash,
        LocalDateTime expiresAt,
        LocalDateTime revokedAt,
        LocalDateTime createdAt) {
}
