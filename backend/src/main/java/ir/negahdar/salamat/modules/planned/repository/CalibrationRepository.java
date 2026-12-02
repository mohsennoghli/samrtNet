package ir.negahdar.salamat.modules.planned.repository;

import ir.negahdar.salamat.modules.planned.model.Calibration;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CalibrationRepository extends JpaRepository<Calibration, Long> {
    long countByNextDueDateBetween(LocalDate from, LocalDate to);
}
