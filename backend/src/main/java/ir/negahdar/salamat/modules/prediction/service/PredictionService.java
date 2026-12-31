package ir.negahdar.salamat.modules.prediction.service;

import ir.negahdar.salamat.modules.prediction.web.PredictionDtos;
import java.util.List;

/**
 * پیش‌بینی خرابی روی داده واقعی (گام ۱۹): امتیاز خطر هر دستگاه از
 * عامل‌های شفاف (سن و عمر باقی‌مانده، تعداد و روند خرابی، MTBF،
 * زمان از آخرین خرابی/PM، PM معوق، کلاس خطر/AEM، هزینه و خرابی
 * تکراری هم‌مدل‌ها) با سطح کم/متوسط/بالا/بحرانی و دلیل فارسی،
 * فهرست پرخرابی و پرخطر با پیشنهاد اقدام، و هشدار هم‌مدل‌ها وقتی
 * دستگاهی خراب می‌شود یا الگوی خرابی گروه بالا می‌رود.
 *
 * <p>محاسبه در ai-service پایتون روی ویژگی‌هایی که جاوا از داده
 * واقعی می‌فرستد انجام می‌شود و اگر پایتون خاموش بود جاوا با همان
 * قواعد حساب می‌کند. مدل آموخته‌شده نیست و با داده کم، کیفیت داده
 * هر دستگاه صادقانه گفته می‌شود.</p>
 */
public interface PredictionService {

    PredictionDtos.Options options();

    /** آمار سطح‌ها، روند و پارتو و فهرست فیلترشده به ترتیب امتیاز. */
    PredictionDtos.Report report(String level, Long locationId,
                                 Long categoryId, String q, String sort);

    /** جزئیات محاسبه یک دستگاه (پنل پرونده دستگاه). */
    PredictionDtos.Detail detail(Long equipmentId);

    PredictionDtos.Settings settings();

    /** ویرایش آستانه‌ها؛ فقط سرپرست نت و مدیر. */
    PredictionDtos.Settings updateSettings(
            PredictionDtos.SettingsRequest dto);

    /** هشدارهای پیش‌بینی، تازه‌ترین اول، با لاگ ارسال. */
    List<PredictionDtos.AlertItem> alerts(String status);

    /**
     * بررسی الگوی خرابی هم‌مدل‌ها و دستگاه‌های پرخطر و ساخت هشدار
     * تازه (با ضدتکرار دوره خنک‌سازی)؛ دکمه صفحه و زمان‌بند روزانه.
     * فقط سرپرست نت و مدیر از صفحه؛ زمان‌بند بدون کاربر صدا می‌زند.
     */
    PredictionDtos.ScanResult scanAlerts(boolean requireManage);

    /** دیده‌شدن هشدار توسط مسئول دستگاه یا سرپرست نت/مدیر. */
    PredictionDtos.AlertItem acknowledge(Long alertId);

    /**
     * وقتی دستور کار تعمیری تازه‌ای ساخته می‌شود: هشدار برای
     * دستگاه‌های هم‌مدل و مسئولانشان (با ضدتکرار). خطای هشدار
     * نباید ساخت دستور کار را خراب کند.
     */
    void onRepairWorkOrder(Long equipmentId, String woNo);

    /** پرخطرترین دستگاه‌ها برای دستیار چتی. */
    List<PredictionDtos.Row> topRisk(int limit);

    /** گزارش اکسل راست‌چین چندشیتی. */
    byte[] reportExcel();
}
