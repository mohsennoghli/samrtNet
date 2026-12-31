package ir.negahdar.salamat.modules.notification.repository;

import ir.negahdar.salamat.modules.notification.model.UserNotification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {
    List<UserNotification> findTop50ByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    long countByUserIdAndReadFalse(Long userId);

    Optional<UserNotification> findByIdAndUserId(Long id, Long userId);

    /** جلوگیری از اعلان تکراری همان هشدار انقضای قرارداد (گام ۱۰). */
    boolean existsByUserIdAndServiceContractIdAndTriggerKey(
            Long userId, Long serviceContractId, String triggerKey);

    /** جلوگیری از اعلان تکراری همان هشدار انقضای گارانتی (گام ۱۰). */
    boolean existsByUserIdAndEquipmentIdAndTriggerKey(
            Long userId, Long equipmentId, String triggerKey);

    /** جلوگیری از اعلان تکراری همان هشدار برگشت جایگزین (گام ۱۱). */
    boolean existsByUserIdAndLoanerAssignmentIdAndTriggerKey(
            Long userId, Long loanerAssignmentId, String triggerKey);

    /** جلوگیری از اعلان تکراری همان هشدار پیدا نشد/UTL (گام ۱۲). */
    boolean existsByUserIdAndMissingCaseIdAndTriggerKey(
            Long userId, Long missingCaseId, String triggerKey);

    /** جلوگیری از اعلان تکراری همان هشدار حداقل موجودی قطعه (گام ۱۴). */
    boolean existsByUserIdAndPartIdAndTriggerKey(
            Long userId, Long partId, String triggerKey);
}
