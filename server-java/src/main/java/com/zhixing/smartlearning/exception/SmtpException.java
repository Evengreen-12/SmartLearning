package com.zhixing.smartlearning.exception;

/**
 * 内部邮件发送异常：不允许把底层 SMTP 细节返回给客户端，统一转换为 50201。
 */
public class SmtpException extends RuntimeException {

    public SmtpException(String message) {
        super(message);
    }

    public SmtpException(String message, Throwable cause) {
        super(message, cause);
    }
}
