package ir.negahdar.salamat.modules.inventory.repository;

import ir.negahdar.salamat.modules.inventory.model.PartEquipment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PartEquipmentRepository
        extends JpaRepository<PartEquipment, Long> {

    List<PartEquipment> findByPartIdOrderByIdAsc(Long partId);

    List<PartEquipment> findByEquipmentIdOrderByIdAsc(Long equipmentId);

    void deleteByPartId(Long partId);

    /** دستگاه‌های مرتبط قطعه؛ برای تطبیق فراخوان قطعه (گام ۹ و ۱۴). */
    @Query("SELECT pe.equipment.id FROM PartEquipment pe "
            + "WHERE pe.part.id = :partId")
    List<Long> findEquipmentIdsByPartId(@Param("partId") Long partId);
}
