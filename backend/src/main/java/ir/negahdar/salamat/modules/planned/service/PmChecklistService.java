package ir.negahdar.salamat.modules.planned.service;

import ir.negahdar.salamat.modules.planned.web.PmChecklistDtos;
import java.util.List;

/**
 * چک‌لیست PM تصویری مرحله‌ای (گام ۷): قالب برای دسته/مدل دستگاه با
 * مرحله‌های انجام شد/نشد، اندازه‌گیری با محدوده مجاز و متن، عکس راهنمای
 * هر مرحله؛ اجرای مرحله‌به‌مرحله تکنسین با نتیجه و عکس هر مرحله، هشدار
 * مرحله ناموفق/خارج از محدوده و ساخت دستور کار اصلاحی، و سابقه اجرا در
 * پرونده دستگاه.
 */
public interface PmChecklistService {

    List<PmChecklistDtos.TemplateResponse> listTemplates();

    /** قالب‌های فعال متناسب با دستگاه: اول مدل خاص، بعد قالب دسته. */
    List<PmChecklistDtos.TemplateResponse> templatesForEquipment(Long equipmentId);

    PmChecklistDtos.TemplateResponse createTemplate(PmChecklistDtos.TemplateRequest request);

    PmChecklistDtos.TemplateResponse updateTemplate(Long id, PmChecklistDtos.TemplateRequest request);

    /** غیرفعال‌کردن قالب (حذف نمی‌شود تا سابقه اجراها بماند). */
    PmChecklistDtos.TemplateResponse deactivateTemplate(Long id);

    /**
     * شروع اجرا؛ اگر برای همان دستور کار اجرای در جریان هست همان برمی‌گردد
     * تا تکنسین ادامه بدهد و اجرای تکراری ساخته نشود.
     */
    PmChecklistDtos.ExecutionResponse startExecution(PmChecklistDtos.StartRequest request);

    PmChecklistDtos.ExecutionResponse getExecution(Long id);

    List<PmChecklistDtos.ExecutionResponse> executionsForEquipment(Long equipmentId);

    List<PmChecklistDtos.ExecutionResponse> executionsForWorkOrder(Long workOrderId);

    /** ثبت نتیجه یک مرحله؛ هشدار ناموفق/خارج از محدوده در پاسخ و اعلان سرپرست. */
    PmChecklistDtos.ExecutionResponse recordStep(Long executionId, Long stepResultId,
                                                 PmChecklistDtos.RecordRequest request);

    /** ساخت دستور کار اصلاحی برای مرحله ناموفق یا خارج از محدوده. */
    PmChecklistDtos.ExecutionResponse createCorrectiveWorkOrder(Long executionId, Long stepResultId);

    /** تمام‌کردن چک‌لیست؛ همه مرحله‌ها و عکس‌های الزامی باید ثبت شده باشند. */
    PmChecklistDtos.ExecutionResponse completeExecution(Long executionId,
                                                        PmChecklistDtos.CompleteRequest request);
}
