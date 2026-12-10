package com.zhixing.smartlearning.service;

/**
 * 邮件发送服务接口：便于在自动化测试中替换为假实现，
 * 真实实现必须真实发送，失败时抛出异常（不允许伪造成功）。
 */
public interface EmailService {

    void sendVerificationCode(String toEmail, String code, String purpose);
}
