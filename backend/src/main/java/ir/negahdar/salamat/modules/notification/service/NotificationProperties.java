package ir.negahdar.salamat.modules.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * پیش‌فرض‌های محیطی ارسال: SMTP_HOST/SMTP_PORT/SMTP_USERNAME/SMTP_PASSWORD/
 * MAIL_FROM برای ایمیل (نصب داکری بیمارستان) و KAVENEGAR_API_KEY/
 * KAVENEGAR_SENDER برای پیامک. تنظیم سرور ایمیل داخل برنامه (دیتابیس)
 * بر این پیش‌فرض‌ها اولویت دارد؛ هیچ رازی داخل repo نیست.
 */
@Component
public class NotificationProperties {

    private final String smtpHost;
    private final int smtpPort;
    private final String smtpUsername;
    private final String smtpPassword;
    private final boolean smtpStartTls;
    private final String mailFrom;
    private final String kavenegarApiKey;
    private final String kavenegarSender;
    private final String kavenegarBaseUrl;

    public NotificationProperties(
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${spring.mail.port:587}") int smtpPort,
            @Value("${spring.mail.username:}") String smtpUsername,
            @Value("${spring.mail.password:}") String smtpPassword,
            @Value("${spring.mail.properties.mail.smtp.starttls.enable:true}") boolean smtpStartTls,
            @Value("${app.notification.mail-from:}") String mailFrom,
            @Value("${app.notification.sms.kavenegar.api-key:}") String kavenegarApiKey,
            @Value("${app.notification.sms.kavenegar.sender:}") String kavenegarSender,
            @Value("${app.notification.sms.kavenegar.base-url:https://api.kavenegar.com}") String kavenegarBaseUrl) {
        this.smtpHost = smtpHost;
        this.smtpPort = smtpPort;
        this.smtpUsername = smtpUsername;
        this.smtpPassword = smtpPassword;
        this.smtpStartTls = smtpStartTls;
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

    public String getSmtpHost() { return smtpHost; }
    public int getSmtpPort() { return smtpPort; }
    public String getSmtpUsername() { return smtpUsername; }
    public String getSmtpPassword() { return smtpPassword; }
    public boolean isSmtpStartTls() { return smtpStartTls; }
    public String getMailFrom() { return mailFrom; }
    public String getKavenegarApiKey() { return kavenegarApiKey; }
    public String getKavenegarSender() { return kavenegarSender; }
    public String getKavenegarBaseUrl() { return kavenegarBaseUrl; }
}
