package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.config.AppConfig;

/**
 * 服务实例工厂：统一组装邮件服务、验证码服务与认证服务。
 *
 * <p>测试可通过 {@link #useEmailServiceForTests} 替换真实 SMTP，
 * 避免向真实邮箱发送测试邮件。</p>
 */
public final class ServiceFactory {

    private static volatile EmailService emailService;
    private static volatile VerificationService verificationService;
    private static volatile AuthService authService;

    private ServiceFactory() {
    }

    public static synchronized void initialize(AppConfig config) {
        wire(new SmtpEmailService(config));
    }

    public static synchronized void useEmailServiceForTests(EmailService fakeEmailService) {
        wire(fakeEmailService);
    }

    private static void wire(EmailService mailService) {
        emailService = mailService;
        verificationService = new VerificationService(mailService);
        authService = new AuthService(verificationService);
    }

    public static AuthService authService() {
        ensureInitialized();
        return authService;
    }

    public static VerificationService verificationService() {
        ensureInitialized();
        return verificationService;
    }

    public static EmailService emailService() {
        ensureInitialized();
        return emailService;
    }

    private static void ensureInitialized() {
        if (authService == null) {
            synchronized (ServiceFactory.class) {
                if (authService == null) {
                    initialize(AppConfig.get());
                }
            }
        }
    }
}
