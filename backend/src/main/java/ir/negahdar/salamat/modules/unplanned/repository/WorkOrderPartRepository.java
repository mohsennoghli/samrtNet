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

    /** قطعات مصرفی یک دستور کار، به ترتیب ثبت (گام ۱۴). */
    List<WorkOrderPart> findByWorkOrderIdOrderByIdAsc(Long workOrderId);

    /** مصرف‌های یک قطعه روی دستور کارها، تازه‌ترین اول (گام ۱۴). */
    List<WorkOrderPart> findTop50ByPartIdOrderByIdDesc(Long partId);

    /** همه مصرف‌های قطعه روی دستور کارهای یک دستگاه (پرونده دستگاه). */
    @Query("SELECT wop FROM WorkOrderPart wop "
            + "WHERE wop.workOrder.equipment.id = :equipmentId "
            + "ORDER BY wop.id DESC")
    List<WorkOrderPart> findByEquipmentId(@Param("equipmentId") Long equipmentId);
}
