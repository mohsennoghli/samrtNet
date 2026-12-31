package ir.negahdar.salamat.modules.pilot.service;

import java.util.List;

/**
 * کاتالوگ مجوزهای سامانه (گام ۲۰): هر مجوز ذخیره‌شده در نقش‌ها با
 * نام فارسی و ماژولش. ماتریس نقش‌ها از همین کاتالوگ و مجوزهای
 * واقعی جدول roles ساخته می‌شود؛ مجوز «*» یعنی مدیر سیستم و همه
 * مجوزها را دارد. مجوز تازه‌ای که در نقش‌ها باشد ولی اینجا نباشد
 * هم در ماتریس با همان کدش نشان داده می‌شود تا چیزی پنهان نماند.
 */
public final class PermissionCatalog {

    public record Permission(String code, String label, String module) {
    }

    public static final List<Permission> ALL = List.of(
            new Permission("equipment:write", "ثبت و ویرایش دستگاه", "تجهیزات"),
            new Permission("repair_request:create", "ثبت درخواست تعمیر", "نت غیر برنامه‌ای"),
            new Permission("repair_request:triage", "بررسی درخواست و تبدیل به دستور کار", "نت غیر برنامه‌ای"),
            new Permission("work_order:manage", "مدیریت دستور کار و تخصیص", "نت غیر برنامه‌ای"),
            new Permission("work_order:execute", "اجرای دستور کار", "نت غیر برنامه‌ای"),
            new Permission("work_order:accept", "تأیید تحویل کار انجام‌شده", "نت غیر برنامه‌ای"),
            new Permission("pm:manage", "برنامه‌ریزی نت، PM، کلاس خطر و قراردادها", "نت برنامه‌ای"),
            new Permission("calibration:write", "ثبت کالیبراسیون", "نت برنامه‌ای"),
            new Permission("inventory:manage", "مدیریت انبار قطعات", "انبار"),
            new Permission("lifecycle:manage", "تصمیم تعمیر یا تعویض و اسقاط", "چرخه عمر"),
            new Permission("report:read", "مشاهده گزارش‌ها", "گزارش و اعتباربخشی"),
            new Permission("report:manage", "تنظیم بسته اسناد اعتباربخشی", "گزارش و اعتباربخشی"),
            new Permission("dashboard:read", "مشاهده داشبورد مدیر", "گزارش و اعتباربخشی"),
            new Permission("prediction:manage", "تنظیم و بررسی هشدار پیش‌بینی خرابی", "پیش‌بینی خرابی"));

    private PermissionCatalog() {
    }
}
