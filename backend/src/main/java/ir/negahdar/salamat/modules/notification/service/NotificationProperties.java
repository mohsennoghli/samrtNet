package ir.negahdar.salamat.modules.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * مشخصات ارسال ایمیل و پیامک فقط از متغیر محیطی خوانده می‌شود و هرگز
 * داخل repo نیست: SMTP_HOST/SMTP_PORT/SMTP_USERNAME/SMTP_PASSWORD/MAIL_FROM
 * برای ایمیل و KAVENEGAR_API_KEY/KAVENEGAR_SENDER برای پیامک کاوه‌نگار.
 */
@Component
public class NotificationProperties {

    private final String smtpHost;
    private final String mailFrom;
    private final String kavenegarApiKey;
    private final String kavenegarSender;
    private final String kavenegarBaseUrl;

    public NotificationProperties(
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${app.notification.mail-from:}") String mailFrom,
            @Value("${app.notification.sms.kavenegar.api-key:}") String kavenegarApiKey,
            @Value("${app.notification.sms.kavenegar.sender:}") String kavenegarSender,
            @Value("${app.notification.sms.kavenegar.base-url:https://api.kavenegar.com}") String kavenegarBaseUrl) {
        this.smtpHost = smtpHost;
        this.mailFrom = mailFrom;
        this.kavenegarApiKey = kavenegarApiKey;
        this.kavenegarSender = kavenegarSender;
        this.kavenegarBaseUrl = kavenegarBaseUrl;
    }

    public boolean isEmailConfigured() {
        return smtpHost != null && !smtpHost.isBlank();
    }

    public boolean isSmsConfigured() {
        return kavenegarApiKey != null && !kavenegarApiKey.isBlank();
    }

    public String getMailFrom() { return mailFrom; }
    public String getKavenegarApiKey() { return kavenegarApiKey; }
    public String getKavenegarSender() { return kavenegarSender; }
    public String getKavenegarBaseUrl() { return kavenegarBaseUrl; }
}
