package ir.negahdar.salamat.modules.lifecycle.service;

import ir.negahdar.salamat.modules.lifecycle.web.LifecycleDtos;

/**
 * تعمیر در برابر تعویض و بازسازی (گام ۱۵): برای هر دستگاه قیمت خرید،
 * سن و عمر باقی‌مانده، هزینه انباشته تعمیر (قطعات خالص از برگشت +
 * اجرت دستور کارها + سهم قرارداد سرویس)، هزینه ۱۲ ماه اخیر، خرابی و
 * روند و زمان خواب حساب و پیشنهاد شفاف ادامه تعمیر/بازسازی/تعویض/
 * اسقاط با دلیل داده می‌شود. تصمیم مدیر جدا ثبت و سابقه‌اش نگه
 * داشته می‌شود.
 */
public interface LifecycleService {

    LifecycleDtos.Options options();

    /** آمار همه دستگاه‌ها و فهرست فیلترشده به ترتیب اولویت. */
    LifecycleDtos.Report report(String recommendation, Long locationId,
                                String riskClass, String q);

    /** جزئیات محاسبه یک دستگاه (پنل پرونده دستگاه). */
    LifecycleDtos.Detail detail(Long equipmentId);

    /** ویرایش قیمت خرید/عمر مفید/قیمت جایگزینی؛ فقط سرپرست و مدیر. */
    LifecycleDtos.Detail updateSettings(
            Long equipmentId, LifecycleDtos.SettingsRequest dto);

    /** ثبت تصمیم مدیر با دلیل؛ فقط سرپرست و مدیر. */
    LifecycleDtos.Detail addDecision(Long equipmentId,
                                     LifecycleDtos.DecisionRequest dto);

    /** گزارش اکسل راست‌چین چندشیتی. */
    byte[] reportExcel();
}
