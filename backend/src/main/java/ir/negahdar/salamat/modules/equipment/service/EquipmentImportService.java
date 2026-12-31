package ir.negahdar.salamat.modules.equipment.service;

import ir.negahdar.salamat.modules.equipment.web.EquipmentImportDtos;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

/**
 * ایمپورت دسته‌ای دستگاه‌ها از فایل اکسل (xlsx) یا CSV:
 * قالب نمونه، پیش‌نمایش با گزارش خطای هر ردیف، ثبت ردیف‌های سالم
 * انتخاب‌شده و دانلود گزارش خطاها. قواعد اعتبارسنجی دقیقاً همان
 * قواعد فرم ثبت دستگاه است و ثبت نهایی از همان مسیر فرم انجام می‌شود.
 */
public interface EquipmentImportService {

    /** قالب اکسل نمونه: ستون‌های فارسی، چند ردیف نمونه، راهنما و فهرست انتخاب‌ها */
    byte[] template();

    /** خواندن و اعتبارسنجی فایل بدون ثبت چیزی؛ وضعیت و دلیل خطای هر ردیف */
    EquipmentImportDtos.Preview preview(MultipartFile file);

    /**
     * ثبت ردیف‌های سالم. اگر rowNumbers خالی باشد همه ردیف‌های سالم ثبت
     * می‌شوند؛ وگرنه فقط ردیف‌های انتخاب‌شده. فایل دوباره اعتبارسنجی
     * می‌شود تا تغییر دیتابیس بین پیش‌نمایش و ثبت، خطای تازه بسازد نه
     * دستگاه تکراری. هر ردیف در تراکنش خودش ثبت می‌شود.
     */
    EquipmentImportDtos.CommitResult commit(MultipartFile file, List<Integer> rowNumbers);

    /** گزارش خطاها به‌صورت اکسل: ردیف‌های خطادار با مقدارها و دلیل فارسی */
    byte[] errorReport(MultipartFile file);
}
