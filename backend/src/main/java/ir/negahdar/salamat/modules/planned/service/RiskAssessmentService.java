package ir.negahdar.salamat.modules.planned.service;

import ir.negahdar.salamat.modules.planned.model.DeviceRiskClass;
import ir.negahdar.salamat.modules.planned.web.RiskDtos;
import java.util.List;

/** کلاس خطر و AEM دستگاه‌ها (گام ۸): فهرست، پرونده، ویرایش سرپرست و گزارش کامل. */
public interface RiskAssessmentService {

    /**
     * فهرست همه دستگاه‌ها با ارزیابی جاری؛ فیلتر کلاس خطر اختیاری است
     * (deviceClass خالی یعنی همه، UNASSESSED یعنی بدون ارزیابی) و
     * مرتب‌سازی با sort انجام می‌شود (aemDesc پیش‌فرض، aemAsc، name).
     */
    List<RiskDtos.Row> list(String deviceClassFilter, String sort);

    /** پرونده خطر یک دستگاه با سابقه ارزیابی‌ها و پیشنهاد عامل سابقه خرابی. */
    RiskDtos.EquipmentRisk getForEquipment(Long equipmentId);

    /** ثبت ارزیابی تازه توسط سرپرست نت/مدیر؛ سابقه قبلی پاک نمی‌شود. */
    RiskDtos.EquipmentRisk update(Long equipmentId, RiskDtos.Update dto);

    /** اعمال فاصله PM پیشنهادی روی برنامه فعال دستگاه (یا ساخت برنامه تازه). */
    RiskDtos.ApplyPmIntervalResult applySuggestedPmInterval(Long equipmentId);

    /** گزارش کامل: توزیع کلاس‌ها، پرخطرها و PM معوق پرخطرها. */
    RiskDtos.Report report();

    /** همان گزارش کامل به‌صورت فایل اکسل راست‌چین با چند شیت فارسی. */
    byte[] reportExcel();

    /** کلاس خطر از متن فیلتر؛ مقدار نامعتبر خطای فارسی می‌دهد. */
    DeviceRiskClass parseDeviceClass(String value);
}
