package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;

import java.util.List;

public interface WorkOrderService {
    public List<WorkOrderDtos.Response> list(Long equipmentId, WorkOrderStatus status);
    public WorkOrderDtos.Response getById(Long id);
    public WorkOrderDtos.Response updateStatus(Long id, String newStatusRaw);
    public WorkOrder findOrThrow(Long id);
    public WorkOrderDtos.Response toResponse(WorkOrder w);
    boolean existsByEquipmentId(Long equipmentId);
}
