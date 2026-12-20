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

    public static ApiException forbidden(String message) {
        return new ApiException(ErrorCode.FORBIDDEN, 403, message);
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

    // ================= 学生端业务 =================

    public static ApiException notFound() {
        return new ApiException(ErrorCode.NOT_FOUND, 404, "资源不存在");
    }

    public static ApiException courseNotFound() {
        return new ApiException(ErrorCode.COURSE_NOT_FOUND, 404, "课程不存在或未发布");
    }

    public static ApiException examNotFound() {
        return new ApiException(ErrorCode.EXAM_NOT_FOUND, 404, "考试不存在或未发布");
    }

    public static ApiException attemptNotFound() {
        return new ApiException(ErrorCode.ATTEMPT_NOT_FOUND, 404, "答卷不存在");
    }

    public static ApiException notEnrolled() {
        return new ApiException(ErrorCode.NOT_ENROLLED, 403, "尚未订阅该课程，无法访问课程内容");
    }

    public static ApiException notCourseOwner() {
        return new ApiException(ErrorCode.NOT_COURSE_OWNER, 403, "只能操作自己负责的课程");
    }

    public static ApiException alreadyEnrolled() {
        return new ApiException(ErrorCode.ALREADY_ENROLLED, 409, "已订阅该课程，请勿重复订阅");
    }

    public static ApiException duplicateSubmit() {
        return new ApiException(ErrorCode.DUPLICATE_SUBMIT, 409, "答卷已提交，请勿重复交卷");
    }

    public static ApiException attemptLimit() {
        return new ApiException(ErrorCode.ATTEMPT_LIMIT, 409, "已达到该考试允许的作答次数");
    }

    public static ApiException examNotAvailable() {
        return new ApiException(ErrorCode.EXAM_NOT_AVAILABLE, 400, "考试当前不可参加");
    }

    public static ApiException attemptClosed() {
        return new ApiException(ErrorCode.ATTEMPT_CLOSED, 400, "答卷已结束，无法继续作答");
    }

    public static ApiException invalidAnswer() {
        return new ApiException(ErrorCode.INVALID_ANSWER, 400, "答案格式不正确");
    }

    public static ApiException resultNotReleased() {
        return new ApiException(ErrorCode.RESULT_NOT_RELEASED, 400, "正式考试成绩尚未发布");
    }

    public static ApiException aiNotConfigured() {
        return new ApiException(ErrorCode.AI_NOT_CONFIGURED, 503,
                "AI 助教尚未配置（缺少 AI_BASE_URL / AI_API_KEY / AI_MODEL），请联系管理员");
    }

    public static ApiException aiUpstreamFailed() {
        return new ApiException(ErrorCode.AI_UPSTREAM_FAILED, 502, "AI 服务调用失败，请稍后重试");
    }

    /** 大模型账号余额不足（上游 402）。 */
    public static ApiException aiInsufficientBalance() {
        return new ApiException(ErrorCode.AI_INSUFFICIENT_BALANCE, 402,
                "AI 服务余额不足，请联系管理员充值后再试");
    }

    public static ApiException validation(String message) {
        return new ApiException(ErrorCode.VALIDATION, 400, message);
    }
}
