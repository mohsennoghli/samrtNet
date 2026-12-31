package ir.negahdar.salamat.modules.prediction.repository;

import ir.negahdar.salamat.modules.prediction.model.PredictionAlert;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionAlertRepository
        extends JpaRepository<PredictionAlert, Long> {

    List<PredictionAlert> findAllByOrderByCreatedAtDescIdDesc();

    List<PredictionAlert> findByEquipmentIdOrderByCreatedAtDescIdDesc(
            Long equipmentId);

    long countByStatus(String status);

    /** ضدتکرار: هشدار هم‌نوع همین گروه از این تاریخ به بعد هست؟ */
    boolean existsByGroupKeyAndAlertTypeAndCreatedAtAfter(
            String groupKey, String alertType, LocalDateTime after);

    /** ضدتکرار هشدار پرخطر یک دستگاه. */
    boolean existsByEquipmentIdAndAlertTypeAndCreatedAtAfter(
            Long equipmentId, String alertType, LocalDateTime after);
}
