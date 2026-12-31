package ir.negahdar.salamat.modules.planned.service;

import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.planned.repository.PmPlanRepository;
import ir.negahdar.salamat.modules.planned.web.PmPlanDtos;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderPriority;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderType;
import ir.negahdar.salamat.modules.unplanned.repository.WorkOrderRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PmPlanServiceImpl implements PmPlanService {

    /** دستور کارهای باز: هنوز بسته نشده‌اند */
    private static final List<WorkOrderStatus> OPEN_STATUSES = List.of(
            WorkOrderStatus.NEW, WorkOrderStatus.ASSIGNED, WorkOrderStatus.IN_PROGRESS,
            WorkOrderStatus.WAITING_PART, WorkOrderStatus.WAITING_DECISION,
            WorkOrderStatus.RETURNED);

    private final PmPlanRepository pmPlanRepository;
    private final WorkOrderRepository workOrderRepository;
    private final EntityManager entityManager;

    public PmPlanServiceImpl(PmPlanRepository pmPlanRepository,
                             WorkOrderRepository workOrderRepository,
                             EntityManager entityManager) {
        this.pmPlanRepository = pmPlanRepository;
        this.workOrderRepository = workOrderRepository;
        this.entityManager = entityManager;
    }

    @Override
    public List<PmPlanDtos.Response> listAll() {
        return pmPlanRepository.findAll().stream()
                .sorted(byDueDate())
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<PmPlanDtos.Response> listInRange(LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return listAll();
        }
        return pmPlanRepository.findAll().stream()
                .filter(p -> p.getNextDueDate() != null
                        && (from == null || !p.getNextDueDate().isBefore(from))
                        && (to == null || !p.getNextDueDate().isAfter(to)))
                .sorted(byDueDate())
                .map(this::toResponse)
                .toList();
    }

    /**
     * برای هر برنامه فعال که سررسید آن رسیده (nextDueDate تا امروز) یک دستور کار PM می‌سازد؛
     * اگر برای همان برنامه یک دستور کار باز وجود داشته باشد، رد می‌شود.
     * وضعیت تجهیز تغییر نمی‌کند.
     */
    @Override
    @Transactional
    public int generateDueWorkOrders() {
        LocalDate today = LocalDate.now();
        List<PmPlan> due = pmPlanRepository.findByActiveTrueAndNextDueDateLessThanEqual(today);
        int created = 0;
        for (PmPlan plan : due) {
            if (workOrderRepository.existsByPmPlanIdAndStatusIn(plan.getId(), OPEN_STATUSES)) {
                continue;
            }
            long seq = ((Number) entityManager
                    .createNativeQuery("SELECT nextval('work_order_seq')")
                    .getSingleResult()).longValue();
            WorkOrder workOrder = new WorkOrder();
            workOrder.setWoNo("WO-" + String.format("%04d", seq));
            workOrder.setEquipment(plan.getEquipment());
            workOrder.setPmPlan(plan);
            workOrder.setType(WorkOrderType.PM);
            workOrder.setStatus(WorkOrderStatus.NEW);
            workOrder.setPriority(WorkOrderPriority.MEDIUM);
            workOrder.setOpenedAt(LocalDateTime.now());
            workOrderRepository.save(workOrder);
            created++;
        }
        return created;
    }

    private static Comparator<PmPlan> byDueDate() {
        return Comparator.comparing(
                PmPlan::getNextDueDate,
                Comparator.nullsLast(Comparator.naturalOrder()));
    }

    private PmPlanDtos.Response toResponse(PmPlan p) {
        return new PmPlanDtos.Response(
                p.getId(),
                p.getEquipment().getId(), p.getEquipment().getName(), p.getEquipment().getCode(),
                p.getIntervalType().name(), p.getIntervalValue(),
                p.getNextDueDate(), p.getNextDueMeter(), p.isActive()
        );
    }
}
