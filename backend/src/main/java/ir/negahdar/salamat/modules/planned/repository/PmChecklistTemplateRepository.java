package ir.negahdar.salamat.modules.planned.repository;

import ir.negahdar.salamat.modules.planned.model.PmChecklistTemplate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PmChecklistTemplateRepository extends JpaRepository<PmChecklistTemplate, Long> {
    List<PmChecklistTemplate> findAllByOrderByActiveDescNameAsc();
    List<PmChecklistTemplate> findByActiveTrueOrderByNameAsc();
}
