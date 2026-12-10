package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.exception.SmtpException;

import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import java.io.UnsupportedEncodingException;
import java.util.Map;
import java.util.Properties;

/**
 * 真实 SMTP 邮件发送（支持 SSL / STARTTLS）。
 *
 * <p>不关闭 TLS 证书校验，不在日志中记录验证码或授权码。</p>
 */
public class SmtpEmailService implements EmailService {

    private static final Map<String, String> PURPOSE_TEXT = Map.of(
            "register", "注册账号",
            "login", "登录账号",
            "reset_password", "重置密码");

    private final AppConfig config;

    public SmtpEmailService(AppConfig config) {
        this.config = config;
    }

    @Override
    public void sendVerificationCode(String toEmail, String code, String purpose) {
        if (!config.smtpConfigured()) {
            throw new SmtpException("SMTP 未配置，无法发送邮件");
        }
        String purposeText = PURPOSE_TEXT.getOrDefault(purpose, "账号");
        String subject = "知行课堂——" + purposeText + "验证码";

        int timeoutMillis = config.smtpTimeoutSeconds() * 1000;
        Properties props = new Properties();
        props.put("mail.smtp.host", config.smtpHost());
        props.put("mail.smtp.port", String.valueOf(config.smtpPort()));
        props.put("mail.smtp.auth", String.valueOf(!config.smtpUsername().isBlank()));
        props.put("mail.smtp.ssl.enable", String.valueOf(config.smtpUseSsl()));
        props.put("mail.smtp.starttls.enable", String.valueOf(config.smtpUseStarttls()));
        props.put("mail.smtp.connectiontimeout", String.valueOf(timeoutMillis));
        props.put("mail.smtp.timeout", String.valueOf(timeoutMillis));
        props.put("mail.smtp.writetimeout", String.valueOf(timeoutMillis));

        Session session = Session.getInstance(props);
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(config.smtpFromEmail(),
                    config.smtpFromName(), "UTF-8"));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
            message.setSubject(subject, "UTF-8");

            MimeMultipart alternative = new MimeMultipart("alternative");

            MimeBodyPart plain = new MimeBodyPart();
            plain.setText(buildPlainText(code, purposeText), "UTF-8");
            alternative.addBodyPart(plain);

            MimeBodyPart html = new MimeBodyPart();
            html.setContent(buildHtml(code, purposeText), "text/html; charset=UTF-8");
            alternative.addBodyPart(html);

            message.setContent(alternative);
            message.saveChanges();

            if (config.smtpUsername().isBlank()) {
                Transport.send(message);
            } else {
                Transport transport = session.getTransport("smtp");
                try {
                    transport.connect(config.smtpHost(), config.smtpPort(),
                            config.smtpUsername(), config.smtpPassword());
                    transport.sendMessage(message, message.getAllRecipients());
                } finally {
                    try {
                        transport.close();
                    } catch (MessagingException ignored) {
                        // 关闭连接的兜底清理
                    }
                }
            }
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new SmtpException("邮件发送失败", e);
        }
    }

    private static String buildPlainText(String code, String purposeText) {
        return "【知行课堂】您的" + purposeText + "验证码为：" + code
                + "，有效期为 5 分钟，请勿泄露给他人。如非本人操作，请忽略本邮件。";
    }

    private static String buildHtml(String code, String purposeText) {
        return "<!DOCTYPE html>\n"
                + "<html lang=\"zh-CN\"><body style=\"margin:0;padding:0;background-color:#f5f7fa;"
                + "font-family:'PingFang SC','Microsoft YaHei',sans-serif;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" "
                + "style=\"background-color:#f5f7fa;padding:32px 16px;\"><tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"480\" cellpadding=\"0\" cellspacing=\"0\" "
                + "style=\"max-width:480px;width:100%;background-color:#ffffff;border-radius:12px;"
                + "overflow:hidden;\">"
                + "<tr><td style=\"background-color:#2f6fed;padding:24px 32px;\">"
                + "<div style=\"color:#ffffff;font-size:20px;font-weight:600;\">知行课堂</div>"
                + "<div style=\"color:#cfe0ff;font-size:13px;margin-top:4px;\">"
                + "SmartLearning 在线学习平台</div></td></tr>"
                + "<tr><td style=\"padding:32px;\">"
                + "<div style=\"color:#1f2937;font-size:16px;\">您正在进行<b>" + purposeText
                + "</b>操作，验证码为：</div>"
                + "<div style=\"margin:24px 0;padding:16px;background-color:#eef3ff;border-radius:8px;"
                + "text-align:center;font-size:32px;letter-spacing:8px;font-weight:700;color:#2f6fed;\">"
                + code + "</div>"
                + "<div style=\"color:#6b7280;font-size:14px;line-height:1.7;\">"
                + "验证码有效期为 <b>5 分钟</b>，请勿向任何人泄露。若您未发起此操作，请忽略本邮件。</div>"
                + "</td></tr>"
                + "<tr><td style=\"padding:16px 32px;border-top:1px solid #e5e7eb;color:#9ca3af;"
                + "font-size:12px;\">本邮件由系统自动发送，请勿直接回复。</td></tr>"
                + "</table></td></tr></table></body></html>";
    }
}
