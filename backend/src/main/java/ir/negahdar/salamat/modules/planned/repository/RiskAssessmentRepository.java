package ir.negahdar.salamat.modules.planned.repository;

import ir.negahdar.salamat.modules.planned.model.RiskAssessment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskAssessmentRepository extends JpaRepository<RiskAssessment, Long> {

    /** سابقه ارزیابی‌های یک دستگاه، تازه‌ترین اول. */
    List<RiskAssessment> findByEquipmentIdOrderByAssessedAtDescIdDesc(Long equipmentId);

    /** ارزیابی جاری یک دستگاه: تازه‌ترین سطر آن. */
    Optional<RiskAssessment> findFirstByEquipmentIdOrderByAssessedAtDescIdDesc(Long equipmentId);

    /** همه ارزیابی‌ها تازه‌ترین اول؛ برای گرفتن جاری هر دستگاه در فهرست و گزارش. */
    List<RiskAssessment> findAllByOrderByAssessedAtDescIdDesc();
}
