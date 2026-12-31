package ir.negahdar.salamat.modules.unplanned.repository;

import ir.negahdar.salamat.modules.unplanned.model.WorkOrderPart;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkOrderPartRepository extends JpaRepository<WorkOrderPart, Long> {

    /** دستگاه‌هایی که این قطعه روی دستور کارشان مصرف شده؛ برای تطبیق فراخوان قطعه (گام ۹). */
    @Query("SELECT DISTINCT wop.workOrder.equipment.id FROM WorkOrderPart wop "
            + "WHERE wop.part.id = :partId")
    List<Long> findEquipmentIdsByPartId(@Param("partId") Long partId);
}
