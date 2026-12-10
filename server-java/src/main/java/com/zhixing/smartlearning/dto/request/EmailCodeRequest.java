package com.zhixing.smartlearning.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record EmailCodeRequest(
        @JsonProperty("email") String email,
        @JsonProperty("purpose") String purpose) {
}
