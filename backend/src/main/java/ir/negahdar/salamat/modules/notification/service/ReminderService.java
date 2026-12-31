package ir.negahdar.salamat.modules.notification.service;

import ir.negahdar.salamat.modules.contract.model.Recall;
import ir.negahdar.salamat.modules.contract.model.ServiceContract;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.loaner.model.LoanerAssignment;
import ir.negahdar.salamat.modules.missing.model.MissingCase;
import ir.negahdar.salamat.modules.notification.web.ReminderDtos;
import ir.negahdar.salamat.modules.inventory.model.Part;
import ir.negahdar.salamat.modules.samemodel.model.SameModelGroupAction;
import java.util.Collection;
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

    /**
     * اطلاع‌رسانی فراخوان (گام ۹) از همان مسیر یادآوری: کانال و حالت تست
     * تنظیمات یادآوری سررسید رعایت می‌شود و هر ارسال در لاگ می‌نشیند؛
     * همان کلید ماشه به همان گیرنده از همان کانال دوبار فرستاده نمی‌شود.
     */
    List<ReminderDtos.LogResponse> sendRecallNotice(
            Recall recall, Collection<User> recipients, String subject,
            String message, String triggerKey);

    /**
     * هشدار انقضای قرارداد سرویس (گام ۱۰) از همان مسیر یادآوری؛ همان
     * کلید ماشه به همان گیرنده از همان کانال دوبار فرستاده نمی‌شود.
     */
    List<ReminderDtos.LogResponse> sendContractNotice(
            ServiceContract contract, Collection<User> recipients,
            String subject, String message, String triggerKey);

    /** هشدار انقضای گارانتی دستگاه (گام ۱۰) از همان مسیر یادآوری. */
    List<ReminderDtos.LogResponse> sendWarrantyNotice(
            Equipment equipment, Collection<User> recipients,
            String subject, String message, String triggerKey);

    /** هشدار برگشت دستگاه جایگزین (گام ۱۱) از همان مسیر یادآوری. */
    List<ReminderDtos.LogResponse> sendLoanerNotice(
            LoanerAssignment assignment, Collection<User> recipients,
            String subject, String message, String triggerKey);

    /** هشدار دستگاه پیدا‌نشده و UTL (گام ۱۲) از همان مسیر یادآوری. */
    List<ReminderDtos.LogResponse> sendMissingNotice(
            MissingCase missingCase, Collection<User> recipients,
            String subject, String message, String triggerKey);

    /** هشدار گروهی دستگاه‌های هم‌مدل (گام ۱۳) از همان مسیر یادآوری. */
    List<ReminderDtos.LogResponse> sendGroupAlertNotice(
            SameModelGroupAction action, Collection<User> recipients,
            String subject, String message, String triggerKey);

    /**
     * هشدار حداقل موجودی و اتمام قطعه انبار (گام ۱۴) از همان مسیر
     * یادآوری؛ همان کلید ماشه به همان گیرنده از همان کانال دوبار
     * فرستاده نمی‌شود.
     */
    List<ReminderDtos.LogResponse> sendPartNotice(
            Part part, Collection<User> recipients,
            String subject, String message, String triggerKey);

    /**
     * هشدار پیش‌بینی خرابی و هم‌مدل‌ها (گام ۱۹) از همان مسیر یادآوری؛
     * همان کلید ماشه به همان گیرنده از همان کانال دوبار فرستاده نمی‌شود.
     */
    List<ReminderDtos.LogResponse> sendPredictionNotice(
            Equipment equipment, Collection<User> recipients,
            String subject, String message, String triggerKey);

    /** اجرای زمان‌بند: فقط وقتی ساعت فعلی با ساعت ارسال تنظیمات یکی است. */
    void runScheduledIfDue();
}
