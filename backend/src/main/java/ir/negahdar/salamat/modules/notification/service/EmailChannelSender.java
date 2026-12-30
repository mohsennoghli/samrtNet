package ir.negahdar.salamat.modules.notification.service;

import ir.negahdar.salamat.modules.notification.model.NotificationChannel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** ارسال ایمیل با Spring Mail؛ مشخصات SMTP از متغیر محیطی می‌آید. */
@Component
public class EmailChannelSender implements ChannelSender {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final NotificationProperties properties;

    public EmailChannelSender(ObjectProvider<JavaMailSender> mailSenderProvider,
                              NotificationProperties properties) {
        this.mailSenderProvider = mailSenderProvider;
        this.properties = properties;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public boolean isConfigured() {
        return properties.isEmailConfigured() && mailSenderProvider.getIfAvailable() != null;
    }

    @Override
    public void send(String destination, String subject, String message) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new IllegalStateException("سرور ایمیل (SMTP) پیکربندی نشده است");
        }
        SimpleMailMessage mail = new SimpleMailMessage();
        if (properties.getMailFrom() != null && !properties.getMailFrom().isBlank()) {
            mail.setFrom(properties.getMailFrom());
        }
        mail.setTo(destination);
        mail.setSubject(subject);
        mail.setText(message);
        mailSender.send(mail);
    }
}
