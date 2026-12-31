package ir.negahdar.salamat.modules.planned.repository;

import ir.negahdar.salamat.modules.planned.model.PmChecklistExecution;
import ir.negahdar.salamat.modules.planned.model.PmChecklistExecutionStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PmChecklistExecutionRepository
        extends JpaRepository<PmChecklistExecution, Long> {
    List<PmChecklistExecution> findByEquipmentIdOrderByStartedAtDescIdDesc(Long equipmentId);
    List<PmChecklistExecution> findByWorkOrderIdOrderByStartedAtDescIdDesc(Long workOrderId);
    Optional<PmChecklistExecution> findFirstByWorkOrderIdAndStatusOrderByStartedAtDescIdDesc(
            Long workOrderId, PmChecklistExecutionStatus status);
}
