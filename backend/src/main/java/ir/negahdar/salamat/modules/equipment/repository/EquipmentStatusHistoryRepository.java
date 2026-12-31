package ir.negahdar.salamat.modules.equipment.repository;

import ir.negahdar.salamat.modules.equipment.model.EquipmentStatusHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EquipmentStatusHistoryRepository extends JpaRepository<EquipmentStatusHistory, Long> {
    /** سابقه وضعیت یک دستگاه به ترتیب ثبت (قدیمی به جدید) */
    List<EquipmentStatusHistory> findByEquipmentIdOrderByIdAsc(Long equipmentId);
}
