package com.zhixing.smartlearning.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 登录 / 刷新令牌统一响应。
 */
public record TokenResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("refresh_token") String refreshToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("expires_in") int expiresIn,
        @JsonProperty("user") UserPublic user) {
}
