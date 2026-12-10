package com.zhixing.smartlearning.model;

/**
 * 已通过 Access Token 校验的当前请求身份。
 */
public record CurrentAuth(User user, long sessionId) {

    /** 存放在 HttpServletRequest attribute 中的键。 */
    public static final String ATTRIBUTE = "com.zhixing.smartlearning.currentAuth";
}
