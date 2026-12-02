package ir.negahdar.salamat.modules.planned.repository;

import ir.negahdar.salamat.modules.planned.model.PmPlan;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PmPlanRepository extends JpaRepository<PmPlan, Long> {
}
