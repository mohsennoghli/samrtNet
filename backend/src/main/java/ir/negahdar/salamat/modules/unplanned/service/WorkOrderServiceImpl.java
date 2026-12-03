package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class WorkOrderServiceImpl implements WorkOrderService {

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

    public WorkOrderServiceImpl(WorkOrderRepository workOrderRepository) {
        this.workOrderRepository = workOrderRepository;
    }

    @Transactional(readOnly = true)
    @Override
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
    @Override
    public WorkOrderDtos.Response getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    /**
     * تغییر وضعیت با اعتبارسنجی گذر مجاز؛
     * بستن (CLOSED) زمان بسته‌شدن را ثبت می‌کند و وضعیت تجهیز را به ACTIVE برمی‌گرداند.
     */
    @Override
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

    @Override
    public WorkOrderDtos.Response complete(Long id, WorkOrderDtos.Complete dto) {
        WorkOrder workOrder = findOrThrow(id);
        WorkOrderStatus current = workOrder.getStatus();
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(WorkOrderStatus.DONE)) {
            throw new IllegalStateException(
                    "ثبت نتیجه از وضعیت «" + current + "» مجاز نیست؛ اول دستور کار را به «در حال انجام» ببرید");
        }
        workOrder.setLaborHours(dto.laborHours());
        workOrder.setCompletedAt(dto.completedAt());
        workOrder.setDelayReason(dto.delayReason() == null ? null : dto.delayReason().trim());
        workOrder.setCompletionNotes(dto.completionNotes() == null ? null : dto.completionNotes().trim());
        workOrder.setStatus(WorkOrderStatus.DONE);
        return toResponse(workOrderRepository.save(workOrder));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByEquipmentId(Long equipmentId) {
        return workOrderRepository.existsByEquipmentId(equipmentId);
    }

    @Override
    public WorkOrder findOrThrow(Long id) {
        return workOrderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("دستور کار یافت نشد: " + id));
    }

    @Override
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
                w.getOpenedAt(), w.getClosedAt(),
                w.getCompletedAt(), w.getDelayReason(), w.getCompletionNotes()
        );
    }
}
