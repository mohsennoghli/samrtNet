package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;

import java.util.List;

public interface WorkOrderService {
    public List<WorkOrderDtos.Response> list(Long equipmentId, WorkOrderStatus status);
    public WorkOrderDtos.Response getById(Long id);
    public WorkOrderDtos.Response updateStatus(Long id, String newStatusRaw);
    /** ثبت نتیجه کار؛ وضعیت به «انجام‌شده، در انتظار تأیید بخش» (DONE) می‌رود
     * و تاریخ انجام، ساعت کارکرد، علت تأخیر و شرح نتیجه ثبت می‌شود و برای
     * بخش درخواست‌کننده و سرپرست اعلان داخل برنامه ساخته می‌شود.
     * فقط از وضعیت‌هایی که گذر به DONE دارند (در حال انجام / برگشت برای اصلاح). */
    public WorkOrderDtos.Response complete(Long id, WorkOrderDtos.Complete dto);
    /**
     * تأیید یا رد تحویل کار انجام‌شده توسط بخش درخواست‌کننده (گام ۶) با
     * امضای دستی: تأیید یعنی بستن دستور کار (CLOSED) و رد یعنی برگشت
     * برای اصلاح (RETURNED) با دلیل الزامی. تکنسین نمی‌تواند کار خودش را
     * تأیید کند مگر مدیر سیستم باشد؛ درخواست‌کننده فقط دستور کار درخواست
     * خودش را تأیید می‌کند و سرپرست نت و مدیر سیستم هم مجازند.
     */
    public WorkOrderDtos.Response decideAcceptance(Long id, Long userId, boolean isAdmin,
                                                   boolean canAccept, boolean canManage,
                                                   WorkOrderDtos.AcceptanceRequest dto);
    /** دستور کارهای ارجاع‌شده به کاربر جاری («کارهای من» تکنسین در موبایل). */
    public List<WorkOrderDtos.Response> listMine(Long userId);
    /**
     * همگام‌سازی صف آفلاین گوشی (گام ۵): عملیات‌ها به ترتیب اعمال می‌شوند؛
     * هر عملیات نتیجه جدا دارد و تعارض یک عملیات، بقیه را متوقف نمی‌کند.
     * canManage یعنی مدیر سیستم/سرپرست نت است و می‌تواند روی دستور کار
     * ارجاع‌شده به دیگری هم ثبت کند؛ تکنسین فقط روی کار خودش.
     */
    public WorkOrderDtos.SyncResponse sync(Long userId, boolean canManage,
                                           WorkOrderDtos.SyncRequest request);
    /**
     * تخصیص/ارجاع دستور کار به تکنسین (گام ۱۸): دستور کار جدید
     * «ارجاع‌شده» می‌شود، دستور کار در حال انجام مسئولش عوض می‌شود و
     * به تکنسین اعلان داخل برنامه می‌رود. انجام‌شده/بسته تخصیص نمی‌گیرد.
     */
    public WorkOrderDtos.Response assign(Long id, Long assigneeId, Long actorId);
    /** ویرایش امن دستور کار (گام ۱۸): اولویت، سرپرست، علت تأخیر، شرح نتیجه. */
    public WorkOrderDtos.Response changePriority(Long id, String priority);
    public WorkOrderDtos.Response changeSupervisor(Long id, Long supervisorId);
    public WorkOrderDtos.Response changeDelayReason(Long id, String delayReason);
    public WorkOrderDtos.Response changeCompletionNotes(Long id, String completionNotes);
    public WorkOrder findOrThrow(Long id);
    public WorkOrderDtos.Response toResponse(WorkOrder w);
    boolean existsByEquipmentId(Long equipmentId);
}
