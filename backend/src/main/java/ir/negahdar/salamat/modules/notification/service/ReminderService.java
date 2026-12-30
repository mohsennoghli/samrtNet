package ir.negahdar.salamat.modules.notification.service;

import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import java.time.LocalDate;
import java.util.List;

/** یادآوری سررسید برنامه‌های نت برنامه‌ای با پیامک و ایمیل. */
public interface ReminderService {

    ReminderDtos.SettingsResponse getSettings();

    ReminderDtos.SettingsResponse updateSettings(ReminderDtos.SettingsUpdate dto);

    List<ReminderDtos.LogResponse> listLogs(int limit);

    /** ارسال پیام آزمایشی به خود مدیر از کانال‌های انتخاب‌شده در تنظیمات. */
    ReminderDtos.TestResult sendTest(Long adminUserId);

    /** بررسی و ارسال یادآوری‌های امروز (دکمه «بررسی و ارسال الان»). */
    ReminderDtos.RunResult runNow();

    /** همان بررسی برای یک تاریخ مشخص؛ زمان‌بند روزانه و تست‌ها از آن استفاده می‌کنند. */
    ReminderDtos.RunResult runForDate(LocalDate today);

    /** اجرای زمان‌بند: فقط وقتی ساعت فعلی با ساعت ارسال تنظیمات یکی است. */
    void runScheduledIfDue();
}
