package ir.negahdar.salamat.modules.contract.repository;

import ir.negahdar.salamat.modules.contract.model.Recall;
import ir.negahdar.salamat.modules.contract.model.RecallStatus;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecallRepository extends JpaRepository<Recall, Long> {
    boolean existsByReferenceNoIgnoreCase(String referenceNo);

    boolean existsByReferenceNoIgnoreCaseAndIdNot(String referenceNo, Long id);

    long countByStatus(RecallStatus status);

    List<Recall> findAllByOrderByIssuedAtDescIdDesc();

    /** فراخوان‌های باز با مهلت تا تاریخ داده‌شده؛ برای یادآوری مهلت فراخوان. */
    List<Recall> findByStatusAndDeadlineIsNotNullAndDeadlineLessThanEqualOrderByDeadlineAsc(
            RecallStatus status, LocalDate deadline);
}
