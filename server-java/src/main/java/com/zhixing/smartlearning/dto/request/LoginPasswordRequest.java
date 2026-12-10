package com.zhixing.smartlearning.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record LoginPasswordRequest(
        @JsonProperty("identifier") String identifier,
        @JsonProperty("password") String password) {
}
