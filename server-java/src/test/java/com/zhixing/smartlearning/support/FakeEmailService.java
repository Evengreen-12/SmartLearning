package com.zhixing.smartlearning.support;

import com.zhixing.smartlearning.exception.SmtpException;
import com.zhixing.smartlearning.service.EmailService;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 测试用邮件发送器：记录验证码，可模拟发送失败，绝不向真实邮箱发信。
 */
public class FakeEmailService implements EmailService {

    private final Map<String, String> codes = new ConcurrentHashMap<>();
    private volatile boolean shouldFail;

    @Override
    public void sendVerificationCode(String toEmail, String code, String purpose) {
        if (shouldFail) {
            throw new SmtpException("模拟 SMTP 发送失败");
        }
        codes.put(key(toEmail, purpose), code);
    }

    public String codeFor(String email, String purpose) {
        return codes.get(key(email, purpose));
    }

    public void setShouldFail(boolean shouldFail) {
        this.shouldFail = shouldFail;
    }

    public void clear() {
        codes.clear();
        shouldFail = false;
    }

    private static String key(String email, String purpose) {
        return email + "|" + purpose;
    }
}
