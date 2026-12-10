package com.zhixing.smartlearning.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record LoginEmailCodeRequest(
        @JsonProperty("email") String email,
        @JsonProperty("code") String code) {
}
