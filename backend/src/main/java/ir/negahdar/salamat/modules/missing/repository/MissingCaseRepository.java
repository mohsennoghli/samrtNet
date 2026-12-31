package ir.negahdar.salamat.modules.missing.repository;

import ir.negahdar.salamat.modules.missing.model.MissingCase;
import ir.negahdar.salamat.modules.missing.model.MissingCaseState;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MissingCaseRepository extends JpaRepository<MissingCase, Long> {

    List<MissingCase> findAllByOrderByReportedAtDescIdDesc();

    List<MissingCase> findByEquipmentIdOrderByReportedAtDescIdDesc(
            Long equipmentId);

    /** پرونده باز دستگاه (جستجو یا UTL)؛ هر دستگاه حداکثر یکی دارد. */
    Optional<MissingCase> findFirstByEquipmentIdAndStateInOrderByReportedAtDescIdDesc(
            Long equipmentId, Collection<MissingCaseState> states);

    boolean existsByEquipmentIdAndStateIn(Long equipmentId,
                                          Collection<MissingCaseState> states);

    long countByState(MissingCaseState state);

    long countByStateAndSearchDeadlineBefore(MissingCaseState state,
                                             LocalDate date);

    /** پرونده‌های در حال جستجو با مهلت تا تاریخ داده‌شده؛ برای هشدار مهلت. */
    List<MissingCase> findByStateAndSearchDeadlineLessThanEqualOrderBySearchDeadlineAsc(
            MissingCaseState state, LocalDate deadline);

    List<MissingCase> findByStateOrderByUtlAtAsc(MissingCaseState state);
}
