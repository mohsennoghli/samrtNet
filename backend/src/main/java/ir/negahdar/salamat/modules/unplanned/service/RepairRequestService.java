package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.modules.unplanned.model.RepairRequest;
import ir.negahdar.salamat.modules.unplanned.web.RepairRequestDtos;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;

import java.util.List;

public interface RepairRequestService {
    public RepairRequestDtos.Response create(RepairRequestDtos.Create dto);
    public List<RepairRequestDtos.Response> listAll();
    public RepairRequestDtos.Response getById(Long id);
    public WorkOrderDtos.Response convertToWorkOrder(Long id);
    /**
     * تبدیل با اولویت و ارجاع مشخص (گام ۱۸، دستیار چتی): اولویت خالی یعنی
     * نگاشت از شدت درخواست؛ تکنسین مشخص یعنی دستور کار «ارجاع‌شده» ساخته
     * می‌شود. اعلان و سابقه را لایه دستیار ثبت می‌کند.
     */
    public WorkOrderDtos.Response convertToWorkOrder(Long id, String priority,
                                                     Long assignedToId, Long supervisorId);
    public RepairRequestDtos.Response reject(Long id, String reason);
    /** ویرایش امن درخواست باز (گام ۱۸): شدت، شرح و سرپرست/ارجاع. */
    public RepairRequestDtos.Response changeSeverity(Long id, String severity);
    public RepairRequestDtos.Response changeDescription(Long id, String description);
    public RepairRequestDtos.Response changeSupervisor(Long id, Long supervisorId);
    /** بردن درخواست جدید به «در حال بررسی» (TRIAGE). */
    public RepairRequestDtos.Response markTriage(Long id);
    public RepairRequest findOrThrow(Long id);
    public RepairRequestDtos.Response toResponse(RepairRequest r);
}
