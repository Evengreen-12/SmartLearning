package com.zhixing.smartlearning.live.common;

/** 统一错误响应体：{ code, message }。 */
public record ErrorResponse(int code, String message) {
}
