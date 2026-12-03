package ir.negahdar.salamat.modules.planned.repository;

import ir.negahdar.salamat.modules.planned.model.PmPlan;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PmPlanRepository extends JpaRepository<PmPlan, Long> {
    long countByActiveTrueAndNextDueDateBefore(LocalDate date);
    List<PmPlan> findByActiveTrueAndNextDueDateLessThanEqual(LocalDate date);
}
