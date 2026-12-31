package ir.negahdar.salamat.modules.notification.service;

import ir.negahdar.salamat.modules.notification.model.NotificationChannel;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;

/**
 * ارسال ایمیل با تنظیم سرور ایمیلی که مدیر در صفحه «یادآوری سررسید»
 * ذخیره کرده است (وگرنه متغیرهای محیطی نصب داکری).
 */
@Component
public class EmailChannelSender implements ChannelSender {

    private final EmailSettingsService emailSettings;

    public EmailChannelSender(EmailSettingsService emailSettings) {
        this.emailSettings = emailSettings;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public boolean isConfigured() {
        return emailSettings.isConfigured();
    }

    @Override
    public void send(String destination, String subject, String message) {
        EmailSettingsService.Effective effective = emailSettings.effective();
        SimpleMailMessage mail = new SimpleMailMessage();
        String from = effective.mailFrom() != null ? effective.mailFrom() : effective.username();
        if (from != null && !from.isBlank()) {
            mail.setFrom(from);
        }
        mail.setTo(destination);
        mail.setSubject(subject);
        mail.setText(message);
        emailSettings.buildMailSender().send(mail);
    }
}
