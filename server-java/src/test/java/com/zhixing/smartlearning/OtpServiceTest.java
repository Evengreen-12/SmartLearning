package com.zhixing.smartlearning;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.security.OtpService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Properties;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 邮箱验证码原语测试。
 */
public class OtpServiceTest {

    private static final Pattern SIX_DIGITS = Pattern.compile("^\\d{6}$");

    @BeforeAll
    static void configure() {
        Properties properties = new Properties();
        properties.setProperty("DB_HOST", "127.0.0.1");
        properties.setProperty("DB_PORT", "3306");
        properties.setProperty("DB_NAME", "smartlearning");
        properties.setProperty("DB_USER", "smartlearning_app");
        properties.setProperty("JWT_SECRET_KEY", "unit-test-jwt-secret-0123456789abcdef");
        properties.setProperty("OTP_SECRET_KEY", "unit-test-otp-secret-0123456789abcdef");
        AppConfig.resetForTests(properties);
    }

    @Test
    void generatesSixDigitCodesWithLeadingZeroSupport() {
        boolean hasLeadingZero = false;
        for (int i = 0; i < 5000; i++) {
            String code = OtpService.generateCode();
            assertTrue(SIX_DIGITS.matcher(code).matches(), "非法验证码: " + code);
            if (code.startsWith("0")) {
                hasLeadingZero = true;
            }
        }
        assertTrue(hasLeadingZero, "应能生成以 0 开头的验证码");
    }

    @Test
    void hashIsDeterministicHmacAndVerifiable() {
        String hashCode = OtpService.hashCode("012345");
        assertEquals(hashCode, OtpService.hashCode("012345"));
        assertEquals(64, hashCode.length());
        assertTrue(OtpService.matches("012345", hashCode));
        assertFalse(OtpService.matches("012346", hashCode));
    }

    @Test
    void differentCodesProduceDifferentHashes() {
        assertFalse(OtpService.hashCode("000001").equals(OtpService.hashCode("000002")));
    }
}
