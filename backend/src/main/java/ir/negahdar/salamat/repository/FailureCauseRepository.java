package ir.negahdar.salamat.repository;

import ir.negahdar.salamat.entity.FailureCause;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FailureCauseRepository extends JpaRepository<FailureCause, Long> {
}
