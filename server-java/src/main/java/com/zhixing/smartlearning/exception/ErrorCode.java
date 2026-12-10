package com.zhixing.smartlearning.exception;

/**
 * 业务错误码，与原 FastAPI 后端保持完全一致。
 *
 * <p>错误响应结构：{"code": 40001, "message": "验证码错误", "detail": null}</p>
 */
public final class ErrorCode {

    private ErrorCode() {
    }

    // 通用
    public static final int INTERNAL = 1000;
    public static final int VALIDATION = 1001;

    // 400
    public static final int INVALID_CODE = 40001;
    public static final int CODE_EXPIRED = 40002;
    public static final int CODE_PURPOSE_MISMATCH = 40003;
    public static final int PASSWORD_POLICY = 40005;
    public static final int INVALID_ROLE = 40006;

    // 401
    public static final int INVALID_CREDENTIALS = 40101;
    public static final int INVALID_TOKEN = 40102;
    public static final int TOKEN_EXPIRED = 40103;
    public static final int TOKEN_REVOKED = 40104;
    public static final int EMAIL_NOT_VERIFIED = 40105;
    public static final int ACCOUNT_DISABLED = 40106;
    public static final int REFRESH_REUSED = 40107;

    // 403
    public static final int FORBIDDEN = 40301;

    // 409
    public static final int USERNAME_TAKEN = 40901;
    public static final int EMAIL_TAKEN = 40902;
    public static final int CODE_ALREADY_USED = 40903;

    // 429
    public static final int RESEND_TOO_SOON = 42901;
    public static final int RATE_LIMITED = 42902;
    public static final int CODE_ATTEMPTS_EXCEEDED = 42903;

    // 502
    public static final int SMTP_FAILED = 50201;
}
