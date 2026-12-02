package ir.negahdar.salamat.service;

import ir.negahdar.salamat.dto.WorkOrderDtos;
import ir.negahdar.salamat.entity.Equipment;
import ir.negahdar.salamat.entity.EquipmentStatus;
import ir.negahdar.salamat.entity.WorkOrder;
import ir.negahdar.salamat.entity.WorkOrderStatus;
import ir.negahdar.salamat.exception.NotFoundException;
import ir.negahdar.salamat.repository.WorkOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class WorkOrderService {

    /** گذرهای مجاز وضعیت دستور کار */
    private static final Map<WorkOrderStatus, Set<WorkOrderStatus>> ALLOWED_TRANSITIONS =
            new EnumMap<>(WorkOrderStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.NEW, Set.of(WorkOrderStatus.ASSIGNED, WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.ASSIGNED, Set.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.IN_PROGRESS, Set.of(
                WorkOrderStatus.WAITING_PART, WorkOrderStatus.WAITING_DECISION,
                WorkOrderStatus.DONE, WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.WAITING_PART, Set.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.WAITING_DECISION, Set.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.DONE, Set.of(WorkOrderStatus.CLOSED));
        ALLOWED_TRANSITIONS.put(WorkOrderStatus.CLOSED, Set.of());
    }

    private final WorkOrderRepository workOrderRepository;

    public WorkOrderService(WorkOrderRepository workOrderRepository) {
        this.workOrderRepository = workOrderRepository;
    }

    @Transactional(readOnly = true)
    public List<WorkOrderDtos.Response> list(Long equipmentId, WorkOrderStatus status) {
        List<WorkOrder> orders;
        if (equipmentId != null && status != null) {
            orders = workOrderRepository.findByEquipmentIdAndStatus(equipmentId, status);
        } else if (equipmentId != null) {
            orders = workOrderRepository.findByEquipmentId(equipmentId);
        } else if (status != null) {
            orders = workOrderRepository.findByStatus(status);
        } else {
            orders = workOrderRepository.findAll();
        }
        return orders.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public WorkOrderDtos.Response getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    /**
     * تغییر وضعیت با اعتبارسنجی گذر مجاز؛
     * بستن (CLOSED) زمان بسته‌شدن را ثبت می‌کند و وضعیت تجهیز را به ACTIVE برمی‌گرداند.
     */
    public WorkOrderDtos.Response updateStatus(Long id, String newStatusRaw) {
        WorkOrder workOrder = findOrThrow(id);
        WorkOrderStatus newStatus;
        try {
            newStatus = WorkOrderStatus.valueOf(newStatusRaw.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("وضعیت نامعتبر: " + newStatusRaw);
        }
        WorkOrderStatus current = workOrder.getStatus();
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(newStatus)) {
            throw new IllegalStateException("گذر وضعیت از " + current + " به " + newStatus + " مجاز نیست");
        }
        workOrder.setStatus(newStatus);
        if (newStatus == WorkOrderStatus.CLOSED) {
            workOrder.setClosedAt(LocalDateTime.now());
            Equipment equipment = workOrder.getEquipment();
            equipment.setStatus(EquipmentStatus.ACTIVE);
        }
        return toResponse(workOrderRepository.save(workOrder));
    }

    public WorkOrder findOrThrow(Long id) {
        return workOrderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("دستور کار یافت نشد: " + id));
    }

    public WorkOrderDtos.Response toResponse(WorkOrder w) {
        return new WorkOrderDtos.Response(
                w.getId(), w.getWoNo(),
                w.getEquipment().getId(), w.getEquipment().getName(),
                w.getRequest() == null ? null : w.getRequest().getId(),
                w.getType().name(),
                w.getAssignedTo() == null ? null : w.getAssignedTo().getId(),
                w.getAssignedTo() == null ? null : w.getAssignedTo().getFullName(),
                w.getSupervisor() == null ? null : w.getSupervisor().getId(),
                w.getFailureMode() == null ? null : w.getFailureMode().getId(),
                w.getFailureCause() == null ? null : w.getFailureCause().getId(),
                w.getPriority().name(), w.getStatus().name(),
                w.getDowntimeHours(), w.getLaborHours(),
                w.getOpenedAt(), w.getClosedAt()
        );
    }
}
