package com.zhixing.smartlearning.live.security;

/** 当前请求的登录用户（由 JWT 与数据库会话校验后写入请求属性）。 */
public record AuthUser(Long id, String username, String displayName, String role) {

    public boolean isTeacher() {
        return "teacher".equals(role);
    }

    public boolean isStudent() {
        return "student".equals(role);
    }
}
