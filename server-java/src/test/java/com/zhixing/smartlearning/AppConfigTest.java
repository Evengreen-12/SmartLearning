package com.zhixing.smartlearning;

import com.zhixing.smartlearning.config.AppConfig;
import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 配置加载与校验测试：缺少必要配置时必须启动失败，不允许使用不安全的默认值。
 */
public class AppConfigTest {

    @Test
    void missingJwtSecretFailsFast() {
        Properties properties = baseProperties();
        properties.setProperty("JWT_SECRET_KEY", "");
        assertThrows(IllegalStateException.class, () -> AppConfig.resetForTests(properties));
    }

    @Test
    void shortJwtSecretFailsFast() {
        Properties properties = baseProperties();
        properties.setProperty("JWT_SECRET_KEY", "too-short");
        assertThrows(IllegalStateException.class, () -> AppConfig.resetForTests(properties));
    }

    @Test
    void validConfigBuildsMysqlUrl() {
        AppConfig.resetForTests(baseProperties());
        String url = AppConfig.get().dbUrl();
        assertTrue(url.startsWith("jdbc:mysql://127.0.0.1:3306/smartlearning?"));
        assertEquals(30, AppConfig.get().accessTokenExpireMinutes());
        assertEquals(7, AppConfig.get().refreshTokenExpireDays());
    }

    private static Properties baseProperties() {
        Properties properties = new Properties();
        properties.setProperty("DB_HOST", "127.0.0.1");
        properties.setProperty("DB_PORT", "3306");
        properties.setProperty("DB_NAME", "smartlearning");
        properties.setProperty("DB_USER", "smartlearning_app");
        properties.setProperty("DB_PASSWORD", "secret");
        properties.setProperty("JWT_SECRET_KEY", "unit-test-jwt-secret-0123456789abcdef");
        properties.setProperty("OTP_SECRET_KEY", "unit-test-otp-secret-0123456789abcdef");
        return properties;
    }
}
