package com.zhixing.smartlearning.model;

import java.time.LocalDateTime;

/**
 * 用户（学生与教师共用一张表，通过 role 区分）。
 */
public record User(
        long id,
        String username,
        String displayName,
        String email,
        String passwordHash,
        String role,
        LocalDateTime emailVerifiedAt,
        String avatarUrl,
        boolean active) {
}
