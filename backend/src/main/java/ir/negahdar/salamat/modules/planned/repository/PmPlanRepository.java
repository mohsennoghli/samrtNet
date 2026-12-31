package ir.negahdar.salamat.modules.planned.repository;

import ir.negahdar.salamat.modules.planned.model.PmPlan;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PmPlanRepository extends JpaRepository<PmPlan, Long> {
    long countByActiveTrueAndNextDueDateBefore(LocalDate date);
    List<PmPlan> findByActiveTrueAndNextDueDateLessThanEqual(LocalDate date);

    /** برنامه‌های PM یک دستگاه؛ برای گزارش کلاس خطر/AEM و اعمال فاصله پیشنهادی. */
    List<PmPlan> findByEquipmentIdOrderByIdAsc(Long equipmentId);

    /**
     * برنامه‌های فعال با سررسید تا تاریخ داده‌شده (شامل عقب‌افتاده‌ها)،
     * همراه تجهیز و مسئول و مکان؛ برای یادآوری سررسید.
     */
    @Query("""
            SELECT p FROM PmPlan p
            JOIN FETCH p.equipment e
            LEFT JOIN FETCH e.responsibleUser
            LEFT JOIN FETCH e.location
            WHERE p.active = true AND p.nextDueDate IS NOT NULL AND p.nextDueDate <= :upTo
            ORDER BY p.nextDueDate
            """)
    List<PmPlan> findActiveWithDueDateUpTo(@Param("upTo") LocalDate upTo);
}
