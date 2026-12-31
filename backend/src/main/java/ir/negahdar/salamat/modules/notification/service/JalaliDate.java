package ir.negahdar.salamat.modules.notification.service;

import java.time.LocalDate;

/** تبدیل تاریخ میلادی به شمسی برای متن پیام یادآوری (مثل ۱۴۰۵/۱۰/۰۹). */
public final class JalaliDate {

    private JalaliDate() {
    }

    public static String format(LocalDate date) {
        int[] jalali = toJalali(date.getYear(), date.getMonthValue(), date.getDayOfMonth());
        return String.format("%04d/%02d/%02d", jalali[0], jalali[1], jalali[2]);
    }

    private static final String[] MONTH_NAMES = {
            "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
            "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"};

    /** اجزای شمسی تاریخ: [سال، ماه، روز] (گام ۱۶، روند ماهانه داشبورد). */
    public static int[] parts(LocalDate date) {
        return toJalali(date.getYear(), date.getMonthValue(),
                date.getDayOfMonth());
    }

    /** نام ماه شمسی (۱ تا ۱۲). */
    public static String monthName(int jalaliMonth) {
        return MONTH_NAMES[jalaliMonth - 1];
    }

    // الگوریتم استاندارد تبدیل میلادی به شمسی (بر پایه روز ژولیانی).
    static int[] toJalali(int gy, int gm, int gd) {
        int[] gDm = {0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334};
        int jy = (gy <= 1600) ? 0 : 979;
        gy -= (gy <= 1600) ? 621 : 1600;
        int gy2 = (gm > 2) ? (gy + 1) : gy;
        long days = 365L * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400
                - 80 + gd + gDm[gm - 1];
        jy += 33 * (days / 12053);
        days %= 12053;
        jy += 4 * (days / 1461);
        days %= 1461;
        if (days > 365) {
            jy += (days - 1) / 365;
            days = (days - 1) % 365;
        }
        int jm = (days < 186) ? 1 + (int) (days / 31) : 7 + (int) ((days - 186) / 30);
        int jd = 1 + (int) ((days < 186) ? (days % 31) : ((days - 186) % 30));
        return new int[]{jy, jm, jd};
    }
}
