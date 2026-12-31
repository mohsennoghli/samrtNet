package ir.negahdar.salamat.modules.samemodel.service;

import ir.negahdar.salamat.modules.samemodel.web.SameModelDtos;
import java.util.List;

/**
 * اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳): گروه‌بندی با سازنده و
 * مدل و دسته، برنامه PM گروهی و دستور کار PM گروهی با پیش‌نمایش و
 * جلوگیری از تکراری، هشدار گروهی با اعلان داخل برنامه و ایمیل/پیامک
 * از مسیر یادآوری و لاگ ارسال، و گزارش گروهی با خروجی اکسل.
 */
public interface SameModelService {

    SameModelDtos.Options options();

    /** فهرست گروه‌ها؛ multiOnly یعنی فقط گروه‌های دو دستگاه به بالا. */
    List<SameModelDtos.GroupSummary> groups(boolean multiOnly, String q);

    SameModelDtos.GroupDetail detail(Long manufacturerId, String model,
                                     Long categoryId);

    SameModelDtos.EquipmentGroup forEquipment(Long equipmentId);

    SameModelDtos.Preview previewPmPlan(SameModelDtos.PmPlanRequest dto);

    SameModelDtos.ActionResult applyPmPlan(SameModelDtos.PmPlanRequest dto);

    SameModelDtos.Preview previewPmWorkOrders(
            SameModelDtos.PmWorkOrdersRequest dto);

    SameModelDtos.ActionResult createPmWorkOrders(
            SameModelDtos.PmWorkOrdersRequest dto);

    SameModelDtos.AlertPreview previewAlert(SameModelDtos.AlertRequest dto);

    SameModelDtos.AlertResult sendAlert(SameModelDtos.AlertRequest dto);

    SameModelDtos.Report report();

    /** اکسل گزارش همه گروه‌ها یا فقط یک گروه (اگر کلید گروه داده شود). */
    byte[] reportExcel(Long manufacturerId, String model, Long categoryId);
}
