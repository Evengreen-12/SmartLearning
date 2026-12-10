package com.zhixing.smartlearning.exception;

/**
 * 统一业务异常：由 ExceptionHandlingFilter 转换为统一 JSON 错误响应。
 */
public class ApiException extends RuntimeException {

    private final int code;
    private final int httpStatus;
    private final Object detail;
    private final boolean commitBeforeThrow;

    public ApiException(int code, int httpStatus, String message) {
        this(code, httpStatus, message, null, false);
    }

    public ApiException(int code, int httpStatus, String message, Object detail) {
        this(code, httpStatus, message, detail, false);
    }

    protected ApiException(int code, int httpStatus, String message,
                           Object detail, boolean commitBeforeThrow) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
        this.detail = detail;
        this.commitBeforeThrow = commitBeforeThrow;
    }

    public int getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public Object getDetail() {
        return detail;
    }

    public boolean isCommitBeforeThrow() {
        return commitBeforeThrow;
    }

    // ================= 工厂方法（消息与原后端一致） =================

    public static ApiException internal() {
        return new ApiException(ErrorCode.INTERNAL, 500, "服务器内部错误");
    }

    public static ApiException invalidCode() {
        return new ApiException(ErrorCode.INVALID_CODE, 400, "验证码错误");
    }

    public static ApiException codeExpired() {
        return new ApiException(ErrorCode.CODE_EXPIRED, 400, "验证码已过期");
    }

    public static ApiException codePurposeMismatch() {
        return new ApiException(ErrorCode.CODE_PURPOSE_MISMATCH, 400, "验证码用途不匹配");
    }

    public static ApiException passwordPolicy() {
        return new ApiException(ErrorCode.PASSWORD_POLICY, 400, "密码不符合规则");
    }

    public static ApiException invalidRole() {
        return new ApiException(ErrorCode.INVALID_ROLE, 400, "角色不合法");
    }

    public static ApiException invalidCredentials() {
        return new ApiException(ErrorCode.INVALID_CREDENTIALS, 401, "用户名或密码错误");
    }

    public static ApiException invalidToken() {
        return new ApiException(ErrorCode.INVALID_TOKEN, 401, "无效或过期的令牌");
    }

    public static ApiException tokenExpired() {
        return new ApiException(ErrorCode.TOKEN_EXPIRED, 401, "令牌已过期");
    }

    public static ApiException tokenRevoked() {
        return new ApiException(ErrorCode.TOKEN_REVOKED, 401, "令牌已被撤销");
    }

    public static ApiException emailNotVerified() {
        return new ApiException(ErrorCode.EMAIL_NOT_VERIFIED, 401, "邮箱尚未验证");
    }

    public static ApiException accountDisabled() {
        return new ApiException(ErrorCode.ACCOUNT_DISABLED, 401, "账号已被禁用");
    }

    /** 旧 Refresh Token 被重用：撤销整个令牌族后立即提交，再返回错误。 */
    public static ApiException refreshReused() {
        return new ApiException(ErrorCode.REFRESH_REUSED, 401,
                "刷新令牌已被使用，会话已失效", null, true);
    }

    public static ApiException forbidden() {
        return new ApiException(ErrorCode.FORBIDDEN, 403, "权限不足");
    }

    public static ApiException usernameTaken() {
        return new ApiException(ErrorCode.USERNAME_TAKEN, 409, "用户名已存在");
    }

    public static ApiException emailTaken() {
        return new ApiException(ErrorCode.EMAIL_TAKEN, 409, "邮箱已被注册");
    }

    public static ApiException codeAlreadyUsed() {
        return new ApiException(ErrorCode.CODE_ALREADY_USED, 409, "验证码已使用");
    }

    public static ApiException resendTooSoon() {
        return new ApiException(ErrorCode.RESEND_TOO_SOON, 429, "验证码发送过于频繁，请稍后再试");
    }

    public static ApiException rateLimited() {
        return new ApiException(ErrorCode.RATE_LIMITED, 429, "发送频率超限，请稍后再试");
    }

    public static ApiException attemptsExceeded() {
        return new ApiException(ErrorCode.CODE_ATTEMPTS_EXCEEDED, 429, "验证码尝试次数过多，请重新获取");
    }

    public static ApiException smtpFailed() {
        return new ApiException(ErrorCode.SMTP_FAILED, 502, "邮件发送失败，请稍后再试");
    }
}
