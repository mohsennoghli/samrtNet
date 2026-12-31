package ir.negahdar.salamat.modules.planned.repository;

import ir.negahdar.salamat.modules.planned.model.PmChecklistTemplateStep;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PmChecklistTemplateStepRepository
        extends JpaRepository<PmChecklistTemplateStep, Long> {
}
