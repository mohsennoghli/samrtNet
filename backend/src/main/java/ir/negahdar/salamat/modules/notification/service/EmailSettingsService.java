package ir.negahdar.salamat.modules.notification.service;

import ir.negahdar.salamat.modules.notification.model.EmailSettings;
import ir.negahdar.salamat.modules.notification.repository.EmailSettingsRepository;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import java.util.Properties;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * تنظیم سرور ایمیل از داخل برنامه: مقدار ذخیره‌شده در دیتابیس بر
 * متغیرهای محیطی اولویت دارد تا اجرای محلی بدون داکر و .env هم کار کند
 * و نصب داکری بیمارستان با env قبلی نشکند. رمز در پاسخ API برنمی‌گردد؛
 * رمز خالی هنگام ذخیره یعنی رمز قبلی بماند.
 */
@Service
@Transactional
public class EmailSettingsService {

    /** تنظیم مؤثر ارسال ایمیل (دیتابیس، وگرنه env). */
    public record Effective(String host, int port, String username, String password,
                            String mailFrom, String securityMode) {
        public boolean configured() {
            return host != null && !host.isBlank();
        }
    }

    private final EmailSettingsRepository repository;
    private final NotificationProperties properties;

    public EmailSettingsService(EmailSettingsRepository repository,
                                NotificationProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public Effective effective() {
        EmailSettings saved = repository.findById(EmailSettings.SINGLETON_ID).orElse(null);
        if (saved != null && saved.getHost() != null && !saved.getHost().isBlank()) {
            return new Effective(saved.getHost().trim(), saved.getPort(),
                    blankToNull(saved.getUsername()), saved.getPassword(),
                    blankToNull(saved.getMailFrom()), saved.getSecurityMode());
        }
        return new Effective(blankToNull(properties.getSmtpHost()), properties.getSmtpPort(),
                blankToNull(properties.getSmtpUsername()), properties.getSmtpPassword(),
                blankToNull(properties.getMailFrom()),
                properties.isSmtpStartTls() ? "STARTTLS" : "NONE");
    }

    public boolean isConfigured() {
        return effective().configured();
    }

    @Transactional(readOnly = true)
    public ReminderDtos.EmailSettingsResponse getSettings() {
        Effective e = effective();
        boolean fromDatabase = repository.findById(EmailSettings.SINGLETON_ID)
                .map(s -> s.getHost() != null && !s.getHost().isBlank()).orElse(false);
        return new ReminderDtos.EmailSettingsResponse(
                e.host() == null ? "" : e.host(), e.port(),
                e.username() == null ? "" : e.username(),
                e.password() != null && !e.password().isBlank(),
                e.mailFrom() == null ? "" : e.mailFrom(),
                e.securityMode(), e.configured(), fromDatabase);
    }

    public ReminderDtos.EmailSettingsResponse updateSettings(
            ReminderDtos.EmailSettingsUpdate dto) {
        String mode = dto.securityMode() == null ? "STARTTLS"
                : dto.securityMode().trim().toUpperCase();
        if (!mode.equals("STARTTLS") && !mode.equals("SSL") && !mode.equals("NONE")) {
            throw new IllegalArgumentException("حالت امنیتی ایمیل نامعتبر است: " + dto.securityMode());
        }
        EmailSettings settings = repository.findById(EmailSettings.SINGLETON_ID)
                .orElseGet(EmailSettings::new);
        settings.setHost(blankToNull(dto.host()));
        settings.setPort(dto.port());
        settings.setUsername(blankToNull(dto.username()));
        if (dto.password() != null && !dto.password().isBlank()) {
            settings.setPassword(dto.password());
        }
        settings.setMailFrom(blankToNull(dto.mailFrom()));
        settings.setSecurityMode(mode);
        repository.save(settings);
        return getSettings();
    }

    /** ساخت فرستنده ایمیل با تنظیم مؤثر فعلی (هر ارسال تازه خوانده می‌شود). */
    public JavaMailSenderImpl buildMailSender() {
        Effective e = effective();
        if (!e.configured()) {
            throw new IllegalStateException(
                    "سرور ایمیل پیکربندی نشده است؛ در صفحه «یادآوری سررسید» تنظیمش کنید");
        }
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(e.host());
        sender.setPort(e.port());
        if (e.username() != null) {
            sender.setUsername(e.username());
        }
        if (e.password() != null && !e.password().isBlank()) {
            sender.setPassword(e.password());
        }
        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", e.username() != null ? "true" : "false");
        props.put("mail.smtp.starttls.enable", "STARTTLS".equals(e.securityMode()) ? "true" : "false");
        props.put("mail.smtp.ssl.enable", "SSL".equals(e.securityMode()) ? "true" : "false");
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        return sender;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
