package ir.negahdar.salamat.modules.unplanned.service;

import ir.negahdar.salamat.common.exception.NotFoundException;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderSyncOperation;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderSyncOperationRepository;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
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

    /** برچسب فارسی وضعیت‌ها برای پیام‌های تعارض همگام‌سازی. */
    private static final Map<WorkOrderStatus, String> STATUS_LABELS = new EnumMap<>(WorkOrderStatus.class);

    static {
        STATUS_LABELS.put(WorkOrderStatus.NEW, "جدید");
        STATUS_LABELS.put(WorkOrderStatus.ASSIGNED, "ارجاع شده");
        STATUS_LABELS.put(WorkOrderStatus.IN_PROGRESS, "در حال انجام");
        STATUS_LABELS.put(WorkOrderStatus.WAITING_PART, "در انتظار قطعه");
        STATUS_LABELS.put(WorkOrderStatus.WAITING_DECISION, "در انتظار تصمیم");
        STATUS_LABELS.put(WorkOrderStatus.DONE, "انجام شده");
        STATUS_LABELS.put(WorkOrderStatus.CLOSED, "بسته شده");
    }

    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderSyncOperationRepository syncOperationRepository;

    public WorkOrderServiceImpl(WorkOrderRepository workOrderRepository,
                                WorkOrderSyncOperationRepository syncOperationRepository) {
        this.workOrderRepository = workOrderRepository;
        this.syncOperationRepository = syncOperationRepository;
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

    @Transactional(readOnly = true)
    @Override
    public List<WorkOrderDtos.Response> listMine(Long userId) {
        return workOrderRepository.findByAssignedToIdOrderByOpenedAtDesc(userId)
                .stream().map(this::toResponse).toList();
    }

    /**
     * همگام‌سازی صف آفلاین: هر عملیات جدا سنجیده می‌شود تا تعارض یکی،
     * بقیه را از بین نبرد. نتیجه هر عملیات با clientOpId ذخیره می‌شود؛
     * ارسال دوباره همان عملیات، نتیجه قبلی را برمی‌گرداند (ALREADY_APPLIED
     * برای اعمال‌شده‌ها) و چیزی دوباره اعمال نمی‌شود. در تعارض، وضعیت
     * سرور دست‌نخورده می‌ماند و ثبت تکنسین روی گوشی نگه داشته می‌شود.
     */
    @Override
    public WorkOrderDtos.SyncResponse sync(Long userId, boolean canManage,
                                           WorkOrderDtos.SyncRequest request) {
        List<WorkOrderDtos.SyncResult> results = new ArrayList<>();
        for (WorkOrderDtos.SyncOperation op : request.operations()) {
            results.add(syncOne(userId, canManage, op));
        }
        return new WorkOrderDtos.SyncResponse(results);
    }

    private WorkOrderDtos.SyncResult syncOne(Long userId, boolean canManage,
                                             WorkOrderDtos.SyncOperation op) {
        String action = op.action() == null ? "" : op.action().trim().toUpperCase();
        var previous = syncOperationRepository.findByClientOpId(op.clientOpId());
        if (previous.isPresent()) {
            WorkOrderSyncOperation stored = previous.get();
            WorkOrder current = workOrderRepository.findById(op.workOrderId()).orElse(null);
            String outcome = WorkOrderSyncOperation.APPLIED.equals(stored.getOutcome())
                    ? "ALREADY_APPLIED" : stored.getOutcome();
            return new WorkOrderDtos.SyncResult(op.clientOpId(), op.workOrderId(), outcome,
                    stored.getMessage(),
                    current == null ? null : current.getStatus().name(),
                    current == null ? null : toResponse(current));
        }

        WorkOrder workOrder = workOrderRepository.findById(op.workOrderId()).orElse(null);
        if (workOrder == null) {
            return record(userId, op, action, WorkOrderSyncOperation.REJECTED,
                    "دستور کار در سرور پیدا نشد (ممکن است حذف شده باشد)؛ ثبت آفلاین شما روی گوشی نگه داشته شد تا گم نشود.",
                    null);
        }

        if (!canManage && workOrder.getAssignedTo() != null
                && !workOrder.getAssignedTo().getId().equals(userId)) {
            return record(userId, op, action, WorkOrderSyncOperation.CONFLICT,
                    "دستور کار " + workOrder.getWoNo() + " در سرور به «"
                            + workOrder.getAssignedTo().getFullName()
                            + "» ارجاع شده است؛ ثبت آفلاین شما اعمال نشد و روی گوشی نگه داشته شد.",
                    workOrder);
        }

        WorkOrderStatus current = workOrder.getStatus();
        return switch (action) {
            case "START" -> syncStart(userId, op, workOrder, current);
            case "COMPLETE" -> syncComplete(userId, op, workOrder, current);
            case "STATUS" -> syncStatus(userId, op, workOrder, current);
            default -> record(userId, op, action, WorkOrderSyncOperation.REJECTED,
                    "نوع عملیات آفلاین نامعتبر است: " + op.action(), workOrder);
        };
    }

    private WorkOrderDtos.SyncResult syncStart(Long userId, WorkOrderDtos.SyncOperation op,
                                               WorkOrder workOrder, WorkOrderStatus current) {
        if (current == WorkOrderStatus.IN_PROGRESS) {
            return record(userId, op, "START", WorkOrderSyncOperation.APPLIED,
                    "شروع کار دستور " + workOrder.getWoNo() + " همگام شد (در سرور هم «در حال انجام» بود).",
                    workOrder);
        }
        if (current == WorkOrderStatus.DONE || current == WorkOrderStatus.CLOSED) {
            return record(userId, op, "START", WorkOrderSyncOperation.CONFLICT,
                    "دستور کار " + workOrder.getWoNo() + " در سرور «" + STATUS_LABELS.get(current)
                            + "» است؛ شروع کاری که آفلاین ثبت کرده بودید اعمال نشد و روی گوشی نگه داشته شد.",
                    workOrder);
        }
        // NEW/ASSIGNED/WAITING_*: شروع کار یعنی پذیرش و رفتن به «در حال انجام».
        workOrder.setStatus(WorkOrderStatus.IN_PROGRESS);
        workOrderRepository.save(workOrder);
        return record(userId, op, "START", WorkOrderSyncOperation.APPLIED,
                "شروع کار دستور " + workOrder.getWoNo() + " همگام شد.", workOrder);
    }

    private WorkOrderDtos.SyncResult syncComplete(Long userId, WorkOrderDtos.SyncOperation op,
                                                  WorkOrder workOrder, WorkOrderStatus current) {
        if (op.laborHours() == null || op.laborHours().compareTo(BigDecimal.ZERO) < 0
                || op.completedAt() == null) {
            return record(userId, op, "COMPLETE", WorkOrderSyncOperation.REJECTED,
                    "ثبت اتمام کار ناقص است (ساعت کار یا تاریخ انجام ندارد)؛ روی گوشی نگه داشته شد تا اصلاح شود.",
                    workOrder);
        }
        if (current == WorkOrderStatus.DONE || current == WorkOrderStatus.CLOSED) {
            return record(userId, op, "COMPLETE", WorkOrderSyncOperation.CONFLICT,
                    "دستور کار " + workOrder.getWoNo() + " در سرور قبلاً «" + STATUS_LABELS.get(current)
                            + "» شده است؛ شرح و ساعت کاری که آفلاین ثبت کرده بودید اعمال نشد و روی گوشی نگه داشته شد تا با سرپرست بررسی شود.",
                    workOrder);
        }
        // از هر وضعیت باز (حتی اگر شروع کار آفلاین به سرور نرسیده باشد) اتمام
        // ثبت می‌شود تا کار انجام‌شده تکنسین به خاطر یک گذر میانی گم نشود.
        workOrder.setLaborHours(op.laborHours());
        workOrder.setCompletedAt(op.completedAt());
        workOrder.setDelayReason(op.delayReason() == null ? null : op.delayReason().trim());
        workOrder.setCompletionNotes(op.completionNotes() == null ? null : op.completionNotes().trim());
        workOrder.setStatus(WorkOrderStatus.DONE);
        workOrderRepository.save(workOrder);
        return record(userId, op, "COMPLETE", WorkOrderSyncOperation.APPLIED,
                "اتمام کار دستور " + workOrder.getWoNo() + " با ساعت کار و شرح انجام همگام شد.",
                workOrder);
    }

    private WorkOrderDtos.SyncResult syncStatus(Long userId, WorkOrderDtos.SyncOperation op,
                                                WorkOrder workOrder, WorkOrderStatus current) {
        WorkOrderStatus target;
        try {
            target = WorkOrderStatus.valueOf(
                    op.targetStatus() == null ? "" : op.targetStatus().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return record(userId, op, "STATUS", WorkOrderSyncOperation.REJECTED,
                    "وضعیت مقصد نامعتبر است: " + op.targetStatus(), workOrder);
        }
        if (target == current) {
            return record(userId, op, "STATUS", WorkOrderSyncOperation.APPLIED,
                    "وضعیت دستور " + workOrder.getWoNo() + " همگام شد (در سرور هم «"
                            + STATUS_LABELS.get(current) + "» بود).", workOrder);
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(target)) {
            return record(userId, op, "STATUS", WorkOrderSyncOperation.CONFLICT,
                    "دستور کار " + workOrder.getWoNo() + " در سرور «" + STATUS_LABELS.get(current)
                            + "» است و نمی‌توان آن را به «" + STATUS_LABELS.get(target)
                            + "» برد؛ ثبت آفلاین شما روی گوشی نگه داشته شد.", workOrder);
        }
        workOrder.setStatus(target);
        if (target == WorkOrderStatus.CLOSED) {
            workOrder.setClosedAt(LocalDateTime.now());
            workOrder.getEquipment().setStatus(EquipmentStatus.ACTIVE);
        }
        workOrderRepository.save(workOrder);
        return record(userId, op, "STATUS", WorkOrderSyncOperation.APPLIED,
                "وضعیت دستور " + workOrder.getWoNo() + " به «" + STATUS_LABELS.get(target)
                        + "» همگام شد.", workOrder);
    }

    private WorkOrderDtos.SyncResult record(Long userId, WorkOrderDtos.SyncOperation op,
                                            String action, String outcome, String message,
                                            WorkOrder workOrder) {
        WorkOrderSyncOperation stored = new WorkOrderSyncOperation();
        stored.setClientOpId(op.clientOpId());
        stored.setUserId(userId);
        stored.setWorkOrderId(op.workOrderId());
        stored.setAction(action.isBlank() ? "UNKNOWN" : action);
        stored.setOutcome(outcome);
        stored.setMessage(message);
        stored.setCreatedAt(LocalDateTime.now());
        syncOperationRepository.save(stored);
        return new WorkOrderDtos.SyncResult(op.clientOpId(), op.workOrderId(), outcome, message,
                workOrder == null ? null : workOrder.getStatus().name(),
                workOrder == null ? null : toResponse(workOrder));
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
