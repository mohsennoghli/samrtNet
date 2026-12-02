package ir.negahdar.salamat.modules.unplanned.repository;

import ir.negahdar.salamat.modules.unplanned.model.FailureCause;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FailureCauseRepository extends JpaRepository<FailureCause, Long> {
}
