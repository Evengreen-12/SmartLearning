package com.zhixing.smartlearning.util;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;

/**
 * JSON 工具：统一 ObjectMapper 配置（UTF-8、忽略未知字段、保留 null 字段）。
 *
 * <p>业务 DTO 统一使用 camelCase 属性并自动序列化为 snake_case，
 * 与 Android / 现有认证接口契约保持一致；已有 @JsonProperty 注解仍优先。</p>
 */
public final class Json {

    public static final ObjectMapper MAPPER = new ObjectMapper()
            .setSerializationInclusion(JsonInclude.Include.ALWAYS)
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private Json() {
    }

    public static String write(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON 序列化失败", e);
        }
    }

    public static <T> T read(String body, Class<T> type) throws JsonProcessingException {
        return MAPPER.readValue(body, type);
    }
}
