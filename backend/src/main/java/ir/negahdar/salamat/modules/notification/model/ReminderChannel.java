package ir.negahdar.salamat.modules.notification.model;

import java.util.List;

/** کانال انتخاب‌شده در تنظیمات یادآوری: پیامک، ایمیل یا هر دو. */
public enum ReminderChannel {
    SMS,
    EMAIL,
    BOTH;

    public List<NotificationChannel> channels() {
        return switch (this) {
            case SMS -> List.of(NotificationChannel.SMS);
            case EMAIL -> List.of(NotificationChannel.EMAIL);
            case BOTH -> List.of(NotificationChannel.SMS, NotificationChannel.EMAIL);
        };
    }
}
