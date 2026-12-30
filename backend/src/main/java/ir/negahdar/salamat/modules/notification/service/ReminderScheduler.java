package ir.negahdar.salamat.modules.notification.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * زمان‌بند یادآوری سررسید: پیش‌فرض هر ساعت بررسی می‌کند و فقط در ساعت
 * ارسال تنظیم‌شده در صفحه «یادآوری سررسید» پیام می‌فرستد؛ لاگ ارسال
 * جلوی تکرار در همان روز را می‌گیرد. با متغیر محیطی NOTIFICATION_CRON
 * می‌شود زمان‌بندی بررسی را عوض کرد.
 */
@Component
public class ReminderScheduler {

    private final ReminderService reminderService;

    public ReminderScheduler(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @Scheduled(cron = "${app.notification.cron:0 0 * * * *}")
    public void checkDueReminders() {
        reminderService.runScheduledIfDue();
    }
}
