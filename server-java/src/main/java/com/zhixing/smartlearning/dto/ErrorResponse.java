package com.zhixing.smartlearning.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 统一错误响应：{"code": 40001, "message": "验证码错误", "detail": null}。
 */
public record ErrorResponse(
        @JsonProperty("code") int code,
        @JsonProperty("message") String message,
        @JsonProperty("detail") Object detail) {
}
