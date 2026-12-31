package ir.negahdar.salamat.modules.notification.web;

import ir.negahdar.salamat.modules.identity.service.AppUserDetails;
import ir.negahdar.salamat.modules.notification.service.EmailSettingsService;
import ir.negahdar.salamat.modules.notification.service.ReminderService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * یادآوری سررسید برنامه‌های نت — فقط مدیر سیستم (در SecurityConfig
 * مسیر /api/notifications/** با دسترسی ADMIN محافظت می‌شود).
 */
@RestController
@RequestMapping("/api/notifications")
public class ReminderController {

    private final ReminderService reminderService;
    private final EmailSettingsService emailSettingsService;

    public ReminderController(ReminderService reminderService,
                              EmailSettingsService emailSettingsService) {
        this.reminderService = reminderService;
        this.emailSettingsService = emailSettingsService;
    }

    /** تنظیم سرور ایمیل (SMTP) داخل برنامه؛ پاسخ رمز را برنمی‌گرداند. */
    @GetMapping("/email-settings")
    public ReminderDtos.EmailSettingsResponse getEmailSettings() {
        return emailSettingsService.getSettings();
    }

    @PutMapping("/email-settings")
    public ReminderDtos.EmailSettingsResponse updateEmailSettings(
            @Valid @RequestBody ReminderDtos.EmailSettingsUpdate dto) {
        return emailSettingsService.updateSettings(dto);
    }

    @GetMapping("/settings")
    public ReminderDtos.SettingsResponse getSettings() {
        return reminderService.getSettings();
    }

    @PutMapping("/settings")
    public ReminderDtos.SettingsResponse updateSettings(
            @Valid @RequestBody ReminderDtos.SettingsUpdate dto) {
        return reminderService.updateSettings(dto);
    }

    @GetMapping("/logs")
    public List<ReminderDtos.LogResponse> listLogs(
            @RequestParam(defaultValue = "50") int limit) {
        return reminderService.listLogs(limit);
    }

    /** ارسال پیام آزمایشی به خود مدیر از کانال‌های انتخاب‌شده. */
    @PostMapping("/test")
    public ReminderDtos.TestResult sendTest(
            @AuthenticationPrincipal AppUserDetails principal) {
        if (principal == null || principal.getUserId() == null) {
            throw new IllegalStateException("کاربر احراز هویت نشده است");
        }
        return reminderService.sendTest(principal.getUserId());
    }

    /** بررسی و ارسال فوری یادآوری‌های امروز، بدون صبر برای زمان‌بند. */
    @PostMapping("/run-now")
    public ReminderDtos.RunResult runNow() {
        return reminderService.runNow();
    }
}
