package ir.negahdar.salamat.modules.loaner.repository;

import ir.negahdar.salamat.modules.loaner.model.LoanerAssignment;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanerAssignmentRepository
        extends JpaRepository<LoanerAssignment, Long> {

    List<LoanerAssignment> findAllByOrderByAssignedAtDescIdDesc();

    /** تحویل باز یک دستگاه جایگزین؛ اگر باشد دستگاه در استفاده است. */
    Optional<LoanerAssignment> findFirstByLoanerEquipmentIdAndReturnedAtIsNullOrderByAssignedAtDescIdDesc(
            Long loanerEquipmentId);

    /** تحویل باز برای دستگاه اصلی؛ یعنی الان جایگزین دارد. */
    Optional<LoanerAssignment> findFirstByBrokenEquipmentIdAndReturnedAtIsNullOrderByAssignedAtDescIdDesc(
            Long brokenEquipmentId);

    List<LoanerAssignment> findByLoanerEquipmentIdOrderByAssignedAtDescIdDesc(
            Long loanerEquipmentId);

    List<LoanerAssignment> findByBrokenEquipmentIdOrderByAssignedAtDescIdDesc(
            Long brokenEquipmentId);

    /** تحویل‌های باز با برگشت مورد انتظار تا تاریخ داده‌شده؛ برای هشدار معوق. */
    List<LoanerAssignment> findByReturnedAtIsNullAndExpectedReturnDateIsNotNullAndExpectedReturnDateLessThanEqualOrderByExpectedReturnDateAsc(
            LocalDate expectedReturnDate);

    boolean existsByLoanerEquipmentIdAndReturnedAtIsNull(Long loanerEquipmentId);

    boolean existsByBrokenEquipmentIdAndReturnedAtIsNull(Long brokenEquipmentId);
}
