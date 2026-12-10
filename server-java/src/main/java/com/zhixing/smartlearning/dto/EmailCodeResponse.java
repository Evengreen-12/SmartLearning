package com.zhixing.smartlearning.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 邮箱验证码发送响应。
 */
public record EmailCodeResponse(
        @JsonProperty("message") String message,
        @JsonProperty("expires_in") int expiresIn,
        @JsonProperty("resend_after") int resendAfter) {
}
