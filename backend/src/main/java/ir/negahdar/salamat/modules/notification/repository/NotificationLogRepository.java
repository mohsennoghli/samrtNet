package ir.negahdar.salamat.modules.notification.repository;

import ir.negahdar.salamat.modules.notification.model.NotificationChannel;
import ir.negahdar.salamat.modules.notification.model.NotificationLog;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    /** جلوگیری از ارسال تکراری همان یادآوری به همان گیرنده از همان کانال. */
    boolean existsByPmPlanIdAndDueDateAndTriggerKeyAndRecipientUserIdAndChannel(
            Long pmPlanId, LocalDate dueDate, String triggerKey,
            Long recipientUserId, NotificationChannel channel);

    List<NotificationLog> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    /** جلوگیری از ارسال تکراری همان اطلاع فراخوان به همان گیرنده از همان کانال (گام ۹). */
    boolean existsByRecallIdAndTriggerKeyAndRecipientUserIdAndChannel(
            Long recallId, String triggerKey, Long recipientUserId,
            NotificationChannel channel);

    List<NotificationLog> findTop50ByRecallIdOrderByCreatedAtDescIdDesc(Long recallId);

    /** جلوگیری از ارسال تکراری همان هشدار انقضای قرارداد (گام ۱۰). */
    boolean existsByServiceContractIdAndTriggerKeyAndRecipientUserIdAndChannel(
            Long serviceContractId, String triggerKey, Long recipientUserId,
            NotificationChannel channel);

    List<NotificationLog> findTop50ByServiceContractIdOrderByCreatedAtDescIdDesc(
            Long serviceContractId);

    /** جلوگیری از ارسال تکراری همان هشدار انقضای گارانتی (گام ۱۰). */
    boolean existsByEquipmentIdAndTriggerKeyAndRecipientUserIdAndChannel(
            Long equipmentId, String triggerKey, Long recipientUserId,
            NotificationChannel channel);

    List<NotificationLog> findTop50ByEquipmentIdOrderByCreatedAtDescIdDesc(
            Long equipmentId);

    /** لاگ ارسال یک هشدار پیش‌بینی خرابی (گام ۱۹) با کلید ماشه آن. */
    List<NotificationLog>
            findByEquipmentIdAndTriggerKeyOrderByCreatedAtDescIdDesc(
                    Long equipmentId, String triggerKey);

    /** جلوگیری از ارسال تکراری همان هشدار برگشت جایگزین (گام ۱۱). */
    boolean existsByLoanerAssignmentIdAndTriggerKeyAndRecipientUserIdAndChannel(
            Long loanerAssignmentId, String triggerKey, Long recipientUserId,
            NotificationChannel channel);

    List<NotificationLog> findTop50ByLoanerAssignmentIdOrderByCreatedAtDescIdDesc(
            Long loanerAssignmentId);

    /** جلوگیری از ارسال تکراری همان هشدار پیدا نشد/UTL (گام ۱۲). */
    boolean existsByMissingCaseIdAndTriggerKeyAndRecipientUserIdAndChannel(
            Long missingCaseId, String triggerKey, Long recipientUserId,
            NotificationChannel channel);

    List<NotificationLog> findTop50ByMissingCaseIdOrderByCreatedAtDescIdDesc(
            Long missingCaseId);

    /** جلوگیری از ارسال تکراری همان هشدار گروهی هم‌مدل‌ها (گام ۱۳). */
    boolean existsByGroupActionIdAndTriggerKeyAndRecipientUserIdAndChannel(
            Long groupActionId, String triggerKey, Long recipientUserId,
            NotificationChannel channel);

    List<NotificationLog> findTop50ByGroupActionIdOrderByCreatedAtDescIdDesc(
            Long groupActionId);

    /** جلوگیری از ارسال تکراری همان هشدار حداقل موجودی قطعه (گام ۱۴). */
    boolean existsByPartIdAndTriggerKeyAndRecipientUserIdAndChannel(
            Long partId, String triggerKey, Long recipientUserId,
            NotificationChannel channel);

    List<NotificationLog> findTop50ByPartIdOrderByCreatedAtDescIdDesc(
            Long partId);

    /** آخرین هشدار قطعه؛ برای تکرار روزانه بدون ارسال تکراری بی‌معنا. */
    java.util.Optional<NotificationLog>
            findTopByPartIdOrderByCreatedAtDescIdDesc(Long partId);
}
