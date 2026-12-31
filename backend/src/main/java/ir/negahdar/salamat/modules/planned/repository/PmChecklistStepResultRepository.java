package ir.negahdar.salamat.modules.planned.repository;

import ir.negahdar.salamat.modules.planned.model.PmChecklistStepResult;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PmChecklistStepResultRepository
        extends JpaRepository<PmChecklistStepResult, Long> {
}
