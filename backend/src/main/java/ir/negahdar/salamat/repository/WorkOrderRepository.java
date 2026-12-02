package ir.negahdar.salamat.repository;

import ir.negahdar.salamat.entity.WorkOrder;
import ir.negahdar.salamat.entity.WorkOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long> {
    List<WorkOrder> findByEquipmentIdAndStatus(Long equipmentId, WorkOrderStatus status);
    List<WorkOrder> findByEquipmentId(Long equipmentId);
    List<WorkOrder> findByStatus(WorkOrderStatus status);
    boolean existsByEquipmentId(Long equipmentId);
}
