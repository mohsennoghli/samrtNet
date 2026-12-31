package ir.negahdar.salamat.modules.contract.repository;

import ir.negahdar.salamat.modules.contract.model.RecallEquipment;
import ir.negahdar.salamat.modules.contract.model.RecallStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecallEquipmentRepository extends JpaRepository<RecallEquipment, Long> {
    List<RecallEquipment> findByRecallIdOrderByIdAsc(Long recallId);

    List<RecallEquipment> findByEquipmentIdOrderByIdDesc(Long equipmentId);

    Optional<RecallEquipment> findByRecallIdAndEquipmentId(Long recallId, Long equipmentId);

    /** همه دستگاه‌های مشمول فراخوان‌های باز؛ برای هشدار روی کارت دستگاه. */
    List<RecallEquipment> findByRecallStatus(RecallStatus status);
}
