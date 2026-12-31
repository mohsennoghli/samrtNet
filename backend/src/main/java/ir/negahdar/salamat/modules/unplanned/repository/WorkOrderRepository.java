package ir.negahdar.salamat.modules.unplanned.repository;

import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long> {
    List<WorkOrder> findByEquipmentIdAndStatus(Long equipmentId, WorkOrderStatus status);
    List<WorkOrder> findByEquipmentId(Long equipmentId);
    List<WorkOrder> findByStatus(WorkOrderStatus status);
    /** دستور کارهای ارجاع‌شده به یک تکنسین («کارهای من» در موبایل)، تازه‌ترین اول. */
    List<WorkOrder> findByAssignedToIdOrderByOpenedAtDesc(Long assignedToId);
    boolean existsByEquipmentId(Long equipmentId);
    boolean existsByPmPlanIdAndStatusIn(Long pmPlanId, Collection<WorkOrderStatus> statuses);
    long countByStatusIn(Collection<WorkOrderStatus> statuses);

    /** شمار دستور کار یک نوع (مثلاً تعمیر) یک دستگاه از یک تاریخ؛ برای عامل سابقه خرابی AEM. */
    long countByEquipmentIdAndTypeAndOpenedAtGreaterThanEqual(
            Long equipmentId, WorkOrderType type, LocalDateTime from);

    /** همه دستور کارها با دستگاه/تکنسین/درخواست برای جست‌وجوی سراسری. */
    @Query("SELECT w FROM WorkOrder w "
            + "LEFT JOIN FETCH w.equipment "
            + "LEFT JOIN FETCH w.assignedTo "
            + "LEFT JOIN FETCH w.failureMode "
            + "LEFT JOIN FETCH w.request r "
            + "LEFT JOIN FETCH r.requester")
    List<WorkOrder> findAllForSearch();
}
