package com.zhixing.smartlearning.exception;

import java.util.List;
import java.util.Map;

/**
 * 请求参数校验失败：HTTP 422，业务码 1001。
 *
 * <p>detail 结构与 FastAPI 的 RequestValidationError 对齐：
 * 数组元素为 {"loc": ["body", "field"], "msg": "...", "type": "..."}。</p>
 */
public class ValidationException extends ApiException {

    private ValidationException(Object detail) {
        super(ErrorCode.VALIDATION, 422, "请求参数校验失败", detail, false);
    }

    public static ValidationException of(List<Map<String, Object>> details) {
        return new ValidationException(details);
    }

    /** JSON 格式错误等无法细分字段时的校验失败。 */
    public static ValidationException malformedJson() {
        return new ValidationException(null);
    }
}
