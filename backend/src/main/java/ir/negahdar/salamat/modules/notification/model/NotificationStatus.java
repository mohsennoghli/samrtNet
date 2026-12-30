package ir.negahdar.salamat.modules.notification.model;

/** وضعیت یک ارسال در لاگ یادآوری‌ها. */
public enum NotificationStatus {
    /** واقعاً ارسال شد. */
    SENT,
    /** ارسال تلاش شد ولی خطا داد (متن خطا در لاگ هست). */
    FAILED,
    /** کانال پیکربندی نشده است (مشخصات SMTP یا پنل پیامک تنظیم نشده). */
    NOT_CONFIGURED,
    /** حالت تست (dry-run): پیام ساخته و ثبت شد ولی ارسال واقعی انجام نشد. */
    DRY_RUN,
    /** گیرنده موبایل/ایمیل نداشت یا اصلاً گیرنده‌ای مشخص نبود. */
    SKIPPED
}
