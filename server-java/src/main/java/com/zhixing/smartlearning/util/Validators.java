package com.zhixing.smartlearning.util;

import com.zhixing.smartlearning.exception.ValidationException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 请求参数校验，规则与原 FastAPI 的 Pydantic 模型保持一致。
 *
 * <p>校验失败统一返回 HTTP 422 / 业务码 1001，detail 结构与 FastAPI 对齐。</p>
 */
public final class Validators {

    private static final Pattern EMAIL = Pattern.compile(
            "^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");
    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9_]{3,32}$");
    private static final Pattern CODE = Pattern.compile("^\\d{6}$");

    private Validators() {
    }

    /** 单字段校验错误。 */
    public static final class FieldError {
        private final String field;
        private final String msg;
        private final String type;

        FieldError(String field, String msg, String type) {
            this.field = field;
            this.msg = msg;
            this.type = type;
        }
    }

    public static void throwIfAny(List<FieldError> errors) {
        if (errors.isEmpty()) {
            return;
        }
        List<Map<String, Object>> details = new ArrayList<>();
        for (FieldError error : errors) {
            Map<String, Object> item = new LinkedHashMap<>();
            List<String> loc = new ArrayList<>();
            loc.add("body");
            loc.add(error.field);
            item.put("loc", loc);
            item.put("msg", error.msg);
            item.put("type", error.type);
            details.add(item);
        }
        throw ValidationException.of(details);
    }

    private static void add(List<FieldError> errors, String field, String msg, String type) {
        errors.add(new FieldError(field, msg, type));
    }

    public static String email(Object raw, String field, List<FieldError> errors) {
        if (raw == null) {
            add(errors, field, "Field required", "missing");
            return null;
        }
        if (!(raw instanceof String text)) {
            add(errors, field, "Input should be a valid string", "string_type");
            return null;
        }
        String value = text.strip().toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.length() > 255 || !EMAIL.matcher(value).matches()) {
            add(errors, field, "value is not a valid email address", "value_error");
            return null;
        }
        return value;
    }

    public static String username(Object raw, String field, List<FieldError> errors) {
        if (raw == null) {
            add(errors, field, "Field required", "missing");
            return null;
        }
        if (!(raw instanceof String text)) {
            add(errors, field, "Input should be a valid string", "string_type");
            return null;
        }
        String value = text.strip().toLowerCase(Locale.ROOT);
        if (!USERNAME.matcher(value).matches()) {
            add(errors, field,
                    "用户名仅允许小写字母、数字、下划线，长度 3~32，且不能包含 @", "value_error");
            return null;
        }
        return value;
    }

    public static String displayName(Object raw, String field, List<FieldError> errors) {
        if (raw == null) {
            add(errors, field, "Field required", "missing");
            return null;
        }
        if (!(raw instanceof String text)) {
            add(errors, field, "Input should be a valid string", "string_type");
            return null;
        }
        String value = text.strip();
        if (value.isEmpty()) {
            add(errors, field, "显示名称不能为空", "value_error");
            return null;
        }
        if (value.length() > 64) {
            add(errors, field, "String should have at most 64 characters", "string_too_long");
            return null;
        }
        return value;
    }

    public static String code6(Object raw, String field, List<FieldError> errors) {
        if (raw == null) {
            add(errors, field, "Field required", "missing");
            return null;
        }
        if (!(raw instanceof String text)) {
            add(errors, field, "Input should be a valid string", "string_type");
            return null;
        }
        if (!CODE.matcher(text).matches()) {
            add(errors, field, "String should match pattern '^\\d{6}$'", "string_pattern_mismatch");
            return null;
        }
        return text;
    }

    public static String password(Object raw, String field, List<FieldError> errors,
                                  int minLength, int maxLength) {
        if (raw == null) {
            add(errors, field, "Field required", "missing");
            return null;
        }
        if (!(raw instanceof String text)) {
            add(errors, field, "Input should be a valid string", "string_type");
            return null;
        }
        if (text.length() < minLength) {
            add(errors, field, "String should have at least " + minLength + " characters",
                    "string_too_short");
            return null;
        }
        if (text.length() > maxLength) {
            add(errors, field, "String should have at most " + maxLength + " characters",
                    "string_too_long");
            return null;
        }
        return text;
    }

    public static String role(Object raw, String field, List<FieldError> errors) {
        if (raw == null) {
            add(errors, field, "Field required", "missing");
            return null;
        }
        if (!(raw instanceof String text)) {
            add(errors, field, "Input should be a valid string", "string_type");
            return null;
        }
        if (!"student".equals(text) && !"teacher".equals(text)) {
            add(errors, field, "Input should be 'student' or 'teacher'", "literal_error");
            return null;
        }
        return text;
    }

    public static String purpose(Object raw, String field, List<FieldError> errors) {
        if (raw == null) {
            add(errors, field, "Field required", "missing");
            return null;
        }
        if (!(raw instanceof String text)) {
            add(errors, field, "Input should be a valid string", "string_type");
            return null;
        }
        if (!"register".equals(text) && !"login".equals(text) && !"reset_password".equals(text)) {
            add(errors, field, "Input should be 'register', 'login' or 'reset_password'",
                    "literal_error");
            return null;
        }
        return text;
    }

    public static String requiredText(Object raw, String field, List<FieldError> errors,
                                      int minLength, int maxLength) {
        if (raw == null) {
            add(errors, field, "Field required", "missing");
            return null;
        }
        if (!(raw instanceof String text)) {
            add(errors, field, "Input should be a valid string", "string_type");
            return null;
        }
        if (text.length() < minLength) {
            add(errors, field, "String should have at least " + minLength + " characters",
                    "string_too_short");
            return null;
        }
        if (maxLength > 0 && text.length() > maxLength) {
            add(errors, field, "String should have at most " + maxLength + " characters",
                    "string_too_long");
            return null;
        }
        return text;
    }
}
