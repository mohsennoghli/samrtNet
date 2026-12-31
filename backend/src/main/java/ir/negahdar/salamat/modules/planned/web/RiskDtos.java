package ir.negahdar.salamat.modules.planned.web;

import ir.negahdar.salamat.modules.planned.model.DeviceRiskClass;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** DTOهای کلاس خطر و AEM دستگاه‌ها (گام ۸) */
public final class RiskDtos {

    private RiskDtos() {
    }

    /**
     * ثبت/ویرایش ارزیابی توسط سرپرست: کلاس خطر دستگاه و چهار عامل AEM.
     * امتیاز AEM، سطح خطر، تصمیم AEM و فاصله PM پیشنهادی را سرور شفاف
     * محاسبه می‌کند و در پاسخ برمی‌گرداند؛ کاربر عدد نهایی را دستی نمی‌زند.
     */
    public record Update(
            @NotNull(message = "کلاس خطر دستگاه (I تا III) الزامی است")
            DeviceRiskClass deviceRiskClass,
            @NotNull(message = "امتیاز کارکرد دستگاه الزامی است")
            @Min(value = 0, message = "امتیاز کارکرد دستگاه نمی‌تواند منفی باشد")
            @Max(value = 30, message = "امتیاز کارکرد دستگاه حداکثر ۳۰ است")
            Integer functionScore,
            @NotNull(message = "امتیاز خطر فیزیکی الزامی است")
            @Min(value = 0, message = "امتیاز خطر فیزیکی نمی‌تواند منفی باشد")
            @Max(value = 25, message = "امتیاز خطر فیزیکی حداکثر ۲۵ است")
            Integer physicalRiskScore,
            @NotNull(message = "امتیاز نیاز نگهداری الزامی است")
            @Min(value = 0, message = "امتیاز نیاز نگهداری نمی‌تواند منفی باشد")
            @Max(value = 25, message = "امتیاز نیاز نگهداری حداکثر ۲۵ است")
            Integer maintenanceNeedScore,
            @NotNull(message = "امتیاز سابقه خرابی الزامی است")
            @Min(value = 0, message = "امتیاز سابقه خرابی نمی‌تواند منفی باشد")
            @Max(value = 20, message = "امتیاز سابقه خرابی حداکثر ۲۰ است")
            Integer failureHistoryScore,
            @Size(max = 1000, message = "توضیح ارزیابی حداکثر ۱۰۰۰ کاراکتر باشد")
            String note
    ) {
    }

    /** یک ارزیابی (جاری یا سابقه) با تجزیه شفاف امتیاز AEM */
    public record Assessment(
            Long id,
            DeviceRiskClass deviceRiskClass,
            String deviceRiskClassLabel,
            Integer functionScore,
            Integer physicalRiskScore,
            Integer maintenanceNeedScore,
            Integer failureHistoryScore,
            Integer aemScore,
            String riskClass,
            String aemDecision,
            Integer suggestedPmIntervalDays,
            String intervalExplanationFa,
            String note,
            String assessedByName,
            LocalDateTime assessedAt
    ) {
    }

    /** سطر فهرست کلاس خطر/AEM: هر دستگاه با ارزیابی جاری‌اش (یا بدون ارزیابی) */
    public record Row(
            Long equipmentId,
            String equipmentCode,
            String equipmentName,
            String categoryName,
            String locationName,
            String responsibleUserName,
            String status,
            boolean assessed,
            boolean highRisk,
            Assessment assessment,
            Long pmPlanId,
            Integer currentPmIntervalDays,
            LocalDate nextPmDueDate,
            boolean pmOverdue,
            Long pmOverdueDays
    ) {
    }

    /** پرونده خطر یک دستگاه: جاری، سابقه، پیشنهاد سابقه خرابی و مجوز ویرایش */
    public record EquipmentRisk(
            Long equipmentId,
            String equipmentCode,
            String equipmentName,
            boolean canEdit,
            long repairWorkOrdersLast12Months,
            int suggestedFailureHistoryScore,
            Row current,
            List<Assessment> history
    ) {
    }

    /** نتیجه اعمال فاصله PM پیشنهادی روی برنامه سرویس دوره‌ای دستگاه */
    public record ApplyPmIntervalResult(
            Long equipmentId,
            Long pmPlanId,
            boolean created,
            Integer previousIntervalDays,
            int appliedIntervalDays,
            LocalDate nextDueDate,
            String messageFa
    ) {
    }

    /**
     * گزارش کامل کلاس خطر/AEM: توزیع کلاس‌ها و سطح‌های AEM، دستگاه‌های
     * پرخطر و PM معوق همان پرخطرها.
     */
    public record Report(
            long equipmentTotal,
            long assessedTotal,
            long unassessedTotal,
            Double averageAemScore,
            Map<String, Long> deviceClassCounts,
            Map<String, Long> riskClassCounts,
            Map<String, Long> aemDecisionCounts,
            List<Row> highRiskDevices,
            List<Row> overduePmHighRiskDevices,
            List<Row> unassessedDevices
    ) {
    }
}
