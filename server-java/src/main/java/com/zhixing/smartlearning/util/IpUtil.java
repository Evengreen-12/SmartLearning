package com.zhixing.smartlearning.util;

import com.zhixing.smartlearning.config.AppConfig;

import javax.servlet.http.HttpServletRequest;

/**
 * 获取客户端 IP，用于验证码发送频率限制。
 */
public final class IpUtil {

    private IpUtil() {
    }

    public static String clientIp(HttpServletRequest request) {
        if (AppConfig.get().trustProxy()) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].strip();
            }
        }
        String remote = request.getRemoteAddr();
        return (remote == null || remote.isBlank()) ? "unknown" : remote;
    }
}
