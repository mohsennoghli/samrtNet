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
}
