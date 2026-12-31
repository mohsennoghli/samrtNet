package ir.negahdar.salamat.common.text;

import java.util.Locale;

/**
 * نرمال‌سازی متن فارسی/لاتین برای جست‌وجو (ظاهر کاربرپسند ۲):
 * ارقام فارسی و عربی به لاتین، ي/ك عربی به ی/ک فارسی، حذف اعراب و
 * کشیدگی، نیم‌فاصله و فاصله‌های اضافه یکدست و حروف لاتین کوچک می‌شوند
 * تا «مانيتور ۰۰۰۲»، «مانیتور 0002» و «MON 0002» یک نتیجه بدهند.
 */
public final class PersianText {

    private PersianText() {
    }

    /** شکل یکدست با فاصله‌های تکی؛ null و خالی به رشته خالی برمی‌گردد. */
    public static String normalize(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (char c : value.toCharArray()) {
            if (c >= '۰' && c <= '۹') {
                out.append((char) ('0' + (c - '۰')));
            } else if (c >= '٠' && c <= '٩') {
                out.append((char) ('0' + (c - '٠')));
            } else if (c == 'ي' || c == 'ى') {
                out.append('ی');
            } else if (c == 'ك') {
                out.append('ک');
            } else if (c == 'ة') {
                out.append('ه');
            } else if (c == 'ؤ') {
                out.append('و');
            } else if (c == 'إ' || c == 'أ' || c == 'آ') {
                out.append('ا');
            } else if (c == '\u200C' || c == '\u00A0') {
                // نیم‌فاصله و فاصله نشکن مثل فاصله معمولی‌اند.
                out.append(' ');
            } else if (c == 'ـ' || (c >= 'ً' && c <= 'ٟ') || c == 'ٰ') {
                // کشیدگی و اعراب در جست‌وجو نقشی ندارند.
            } else {
                out.append(c);
            }
        }
        return out.toString()
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }

    /**
     * شکل فشرده بدون فاصله و جداکننده‌های کد (-، _، /، .) تا کد با هر
     * جداکننده‌ای نوشته شود («MED 0001»، «med-0001»، «MED0001») یکی باشد.
     */
    public static String compact(String value) {
        return normalize(value).replaceAll("[\\s\\-_/\\\\.]+", "");
    }

    /**
     * آیا متن جست‌وجو در مقدار هست؟ هم شکل فشرده (برای کد و چسبیده‌نویسی)
     * و هم همه واژه‌ها جدا جدا (برای «مانیتور ccU» با ترتیب آزاد) سنجیده می‌شود.
     */
    public static boolean matches(String query, String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String compactQuery = compact(query);
        if (compactQuery.isEmpty()) {
            return false;
        }
        if (compact(value).contains(compactQuery)) {
            return true;
        }
        String normalizedValue = normalize(value);
        for (String token : normalize(query).split(" ")) {
            if (!token.isEmpty() && !normalizedValue.contains(token)) {
                return false;
            }
        }
        return true;
    }
}
