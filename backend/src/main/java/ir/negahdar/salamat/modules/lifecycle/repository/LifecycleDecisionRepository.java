package ir.negahdar.salamat.modules.lifecycle.repository;

import ir.negahdar.salamat.modules.lifecycle.model.LifecycleDecision;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LifecycleDecisionRepository
        extends JpaRepository<LifecycleDecision, Long> {

    /** سابقه تصمیم‌های یک دستگاه، تازه‌ترین اول. */
    List<LifecycleDecision> findByEquipmentIdOrderByDecidedAtDescIdDesc(
            Long equipmentId);

    /** همه تصمیم‌ها تازه‌ترین اول؛ برای گزارش و آخرین تصمیم هر دستگاه. */
    List<LifecycleDecision> findAllByOrderByDecidedAtDescIdDesc();
}
