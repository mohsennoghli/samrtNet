package ir.negahdar.salamat.modules.equipment.web;

import java.util.List;
import java.util.Map;

/**
 * پاسخ‌های ایمپورت دسته‌ای دستگاه‌ها از اکسل/CSV:
 * پیش‌نمایش ردیف‌ها با وضعیت سالم/خطا و دلیل فارسی هر خطا،
 * و گزارش نتیجه ثبت نهایی (چند ثبت شد، چند رد شد و چرا).
 */
public final class EquipmentImportDtos {

    private EquipmentImportDtos() {
    }

    /**
     * یک ردیف فایل در پیش‌نمایش. شماره ردیف همان شماره ردیف در اکسل است
     * (سرستون ردیف ۱ است) تا کاربر ردیف را در فایل خودش پیدا کند.
     * values مقدارهای خوانده‌شده از فایل با کلید انگلیسی فیلد است
     * (code, name, category, manufacturer, model, serialNo, udi,
     * location, responsible, status, purchaseDate, warrantyEnd).
     */
    public record PreviewRow(
            int rowNumber,
            boolean valid,
            List<String> errors,
            Map<String, String> values
    ) {
    }

    /** پیش‌نمایش کل فایل قبل از ثبت؛ هیچ چیزی هنوز در دیتابیس ثبت نشده است */
    public record Preview(
            String fileName,
            int totalRows,
            int validCount,
            int errorCount,
            List<String> warnings,
            List<PreviewRow> rows
    ) {
    }

    /** دستگاه ثبت‌شده از یک ردیف فایل، با کد نهایی (دستی یا خودکار) */
    public record CreatedRow(int rowNumber, Long id, String code, String name) {
    }

    /** ردیف ثبت‌نشده و دلیل فارسی آن */
    public record SkippedRow(int rowNumber, String name, List<String> errors) {
    }

    /** گزارش نتیجه ثبت: ثبت‌شده‌ها، ردشده‌های خطادار و سالم‌های انتخاب‌نشده */
    public record CommitResult(
            int createdCount,
            int errorCount,
            int notSelectedCount,
            List<CreatedRow> created,
            List<SkippedRow> skipped
    ) {
    }
}
