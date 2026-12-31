package ir.negahdar.salamat.modules.reports.service;

import ir.negahdar.salamat.modules.reports.web.ReportDtos;
import java.time.LocalDate;
import java.util.List;

/**
 * گزارش‌های اعتباربخشی بیمارستان: خلاصه آماری قدیمی و CSV آن، و بسته
 * اسناد اعتباربخشی گام ۱۷ (چک‌لیست آمادگی، شاخص‌ها، جدول‌های کامل،
 * خروجی اکسل/PDF و دانلود یکجای اسناد پیوست به صورت zip).
 */
public interface ReportService {

    ReportDtos.AccreditationPack getAccreditationPack();

    String getAccreditationCsv();

    /** گزینه‌های فیلتر بخش/دسته و تنظیم سربرگ بسته اسناد. */
    ReportDtos.Options options();

    /** ویرایش نام بیمارستان/واحد سربرگ؛ فقط سرپرست نت/مدیر بیمارستان/مدیر سیستم. */
    ReportDtos.Settings updateSettings(String hospitalName, String unitName);

    /**
     * بسته اسناد در بازه و فیلتر بخش/دسته. فعالیت‌های دوره (PM و
     * کالیبراسیون و دستور کار انجام‌شده) با بازه سنجیده می‌شوند و
     * وضعیت جاری (معوق‌ها و پوشش‌ها) همین لحظه است.
     */
    ReportDtos.Pack pack(LocalDate from, LocalDate to, Long locationId,
                         Long categoryId);

    byte[] packExcel(LocalDate from, LocalDate to, Long locationId,
                     Long categoryId);

    byte[] packPdf(LocalDate from, LocalDate to, Long locationId,
                   Long categoryId);

    /** zip اسناد پیوست انتخاب‌شده؛ فایل گمشده در فهرست داخل zip می‌آید. */
    byte[] attachmentsZip(List<Long> attachmentIds);
}
