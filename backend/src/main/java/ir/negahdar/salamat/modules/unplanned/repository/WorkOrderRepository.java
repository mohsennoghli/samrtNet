package ir.negahdar.salamat.modules.unplanned.repository;

import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrderStatus;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long> {
    List<WorkOrder> findByEquipmentIdAndStatus(Long equipmentId, WorkOrderStatus status);
    List<WorkOrder> findByEquipmentId(Long equipmentId);
    List<WorkOrder> findByStatus(WorkOrderStatus status);
    /** دستور کارهای ارجاع‌شده به یک تکنسین («کارهای من» در موبایل)، تازه‌ترین اول. */
    List<WorkOrder> findByAssignedToIdOrderByOpenedAtDesc(Long assignedToId);
    boolean existsByEquipmentId(Long equipmentId);
    boolean existsByPmPlanIdAndStatusIn(Long pmPlanId, Collection<WorkOrderStatus> statuses);
    long countByStatusIn(Collection<WorkOrderStatus> statuses);
}
