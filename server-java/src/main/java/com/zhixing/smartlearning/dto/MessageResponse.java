package com.zhixing.smartlearning.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 仅包含 message 的通用响应。
 */
public record MessageResponse(@JsonProperty("message") String message) {
}
