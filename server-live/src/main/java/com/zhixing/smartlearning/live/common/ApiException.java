package com.zhixing.smartlearning.live.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** 统一业务异常：携带业务码与 HTTP 状态，避免向前端暴露堆栈或敏感信息。 */
@Getter
public class ApiException extends RuntimeException {

    private final int code;
    private final HttpStatus status;

    public ApiException(int code, String message, HttpStatus status) {
        super(message);
        this.code = code;
        this.status = status;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(40001, message, HttpStatus.BAD_REQUEST);
    }

    public static ApiException unauthorized(int code, String message) {
        return new ApiException(code, message, HttpStatus.UNAUTHORIZED);
    }

    public static ApiException forbidden(String message) {
        return new ApiException(40301, message, HttpStatus.FORBIDDEN);
    }

    public static ApiException notFound(String message) {
        return new ApiException(40401, message, HttpStatus.NOT_FOUND);
    }

    public static ApiException serverError(String message) {
        return new ApiException(50001, message, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
