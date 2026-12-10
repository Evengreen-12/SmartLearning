package com.zhixing.smartlearning.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ResetPasswordRequest(
        @JsonProperty("email") String email,
        @JsonProperty("code") String code,
        @JsonProperty("new_password") String newPassword) {
}
