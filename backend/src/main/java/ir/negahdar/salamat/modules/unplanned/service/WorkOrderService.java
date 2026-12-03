package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;

import java.util.List;

public interface WorkOrderService {
    public List<WorkOrderDtos.Response> list(Long equipmentId, WorkOrderStatus status);
    public WorkOrderDtos.Response getById(Long id);
    public WorkOrderDtos.Response updateStatus(Long id, String newStatusRaw);
    /** ثبت نتیجه کار؛ وضعیت به «انجام شده» می‌رود و تاریخ انجام، ساعت کارکرد،
     * علت تأخیر و شرح نتیجه ثبت می‌شود. فقط از وضعیت‌هایی که گذر به DONE دارند. */
    public WorkOrderDtos.Response complete(Long id, WorkOrderDtos.Complete dto);
    public WorkOrder findOrThrow(Long id);
    public WorkOrderDtos.Response toResponse(WorkOrder w);
    boolean existsByEquipmentId(Long equipmentId);
}
