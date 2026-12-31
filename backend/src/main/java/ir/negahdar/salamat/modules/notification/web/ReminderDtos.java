package ir.negahdar.salamat.modules.notification.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** DTOهای یادآوری سررسید؛ هیچ رمز یا کلیدی در پاسخ‌ها برنمی‌گردد. */
public final class ReminderDtos {

    private ReminderDtos() {
    }

    public record SettingsUpdate(
            boolean enabled,
            @NotBlank(message = "کانال ارسال الزامی است") String channel,
            @NotEmpty(message = "دست‌کم یک روز قبل از سررسید انتخاب کنید")
            List<@Min(value = 0, message = "روز قبل از سررسید نمی‌تواند منفی باشد")
                    @Max(value = 365, message = "روز قبل از سررسید حداکثر ۳۶۵ است") Integer> daysBefore,
            @NotBlank(message = "ساعت ارسال الزامی است")
            @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$",
                    message = "ساعت ارسال باید مثل 08:00 باشد") String sendTime,
            @NotBlank(message = "گیرنده یادآوری الزامی است") String recipientMode,
            @Min(value = 0, message = "تکرار عقب‌افتاده نمی‌تواند منفی باشد")
            @Max(value = 365, message = "تکرار عقب‌افتاده حداکثر ۳۶۵ روز است")
            int overdueRepeatDays,
            @NotBlank(message = "قالب پیام الزامی است")
            @Size(max = 1000, message = "قالب پیام حداکثر ۱۰۰۰ کاراکتر باشد") String messageTemplate,
            boolean dryRun
    ) {
    }

    public record SettingsResponse(
            boolean enabled,
            String channel,
            List<Integer> daysBefore,
            String sendTime,
            String recipientMode,
            int overdueRepeatDays,
            String messageTemplate,
            boolean dryRun,
            boolean emailConfigured,
            boolean smsConfigured
    ) {
    }

    public record LogResponse(
            Long id,
            Long pmPlanId,
            String equipmentName,
            String equipmentCode,
            String dueDate,
            String triggerKey,
            String recipientName,
            String destination,
            String channel,
            String status,
            String message,
            String errorMessage,
            String createdAt
    ) {
    }

    /** نتیجه یک اجرای بررسی یادآوری‌ها (دستی یا زمان‌بند). */
    public record RunResult(
            boolean enabled,
            int plansChecked,
            int remindersCreated,
            int sent,
            int dryRun,
            int notConfigured,
            int failed,
            int skipped,
            int duplicatesSkipped
    ) {
    }

    public record TestResult(List<LogResponse> logs) {
    }

    /**
     * تنظیم سرور ایمیل از داخل برنامه؛ رمز خالی یعنی رمز قبلی بماند.
     * هاست خالی یعنی تنظیم دیتابیس پاک شود و env پیش‌فرض برگردد.
     */
    public record EmailSettingsUpdate(
            @Size(max = 200, message = "هاست سرور ایمیل حداکثر ۲۰۰ کاراکتر باشد") String host,
            @Min(value = 1, message = "پورت سرور ایمیل نامعتبر است")
            @Max(value = 65535, message = "پورت سرور ایمیل نامعتبر است") int port,
            @Size(max = 200, message = "نام کاربری ایمیل حداکثر ۲۰۰ کاراکتر باشد") String username,
            @Size(max = 500, message = "رمز ایمیل حداکثر ۵۰۰ کاراکتر باشد") String password,
            @Size(max = 200, message = "ایمیل فرستنده حداکثر ۲۰۰ کاراکتر باشد") String mailFrom,
            String securityMode
    ) {
    }

    /** پاسخ تنظیم سرور ایمیل؛ خود رمز هرگز برنمی‌گردد، فقط ثبت بودنش. */
    public record EmailSettingsResponse(
            String host,
            int port,
            String username,
            boolean passwordSet,
            String mailFrom,
            String securityMode,
            boolean configured,
            boolean fromDatabase
    ) {
    }
}
