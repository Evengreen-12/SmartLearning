package com.zhixing.smartlearning.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RegisterRequest(
        @JsonProperty("username") String username,
        @JsonProperty("display_name") String displayName,
        @JsonProperty("email") String email,
        @JsonProperty("code") String code,
        @JsonProperty("password") String password,
        @JsonProperty("role") String role) {
}
