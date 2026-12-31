package ir.negahdar.salamat.modules.prediction.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** DTOهای پیش‌بینی خرابی و هشدار هم‌مدل‌ها (گام ۱۹). */
public final class PredictionDtos {

    private PredictionDtos() {
    }

    public record Option(Long id, String name) {
    }

    public record Options(List<Option> locations, List<Option> categories) {
    }

    /** یک عامل امتیاز با امتیاز، سقف و توضیح فارسی قابل مشاهده. */
    public record Factor(String key, String label, int points, int max,
                         String detail) {
    }

    /** پیشنهاد اقدام با لینک صفحه مرتبط (route فرانت‌اند). */
    public record Action(String code, String label, String detail,
                         String route) {
    }

    public record Row(
            Long equipmentId, String code, String name,
            String manufacturerName, String model,
            Long locationId, String locationName,
            Long categoryId, String categoryName,
            String status, String statusLabel,
            String responsibleName,
            int score, String level, String levelLabel,
            Double ageYears, Integer expectedLifeYears,
            Double remainingLifeYears,
            int failuresTotal, int failures12, int failuresPrev12,
            int failures90, String trendLabel,
            Double mtbfDays, LocalDate lastFailureDate,
            Integer daysSinceLastFailure,
            LocalDate lastPmDate, Integer daysSinceLastPm,
            LocalDate nextPmDue, Integer pmOverdueDays,
            boolean hasActivePmPlan,
            String deviceRiskClass, String deviceRiskClassLabel,
            Integer aemScore,
            BigDecimal cost12, Double costRatio12Pct,
            int sameModelCount, int sameModelFailures90,
            int repeatCauseCount12, List<String> lowStockParts,
            String dataQuality, String dataQualityLabel,
            List<Factor> factors, List<String> reasons,
            List<Action> actions) {
    }

    public record Stats(
            int equipmentTotal, int low, int medium, int high,
            int critical, int highOrCritical, int frequentFailures,
            int pmOverdue, int openAlerts, double averageScore,
            int failures12Total, int withoutFailureHistory) {
    }

    /** یک ماه روند خرابی (شمسی) برای نمودار. */
    public record TrendMonth(String label, int failures,
                             BigDecimal cost) {
    }

    /** علت خرابی در پارتو ۱۲ ماه اخیر. */
    public record ParetoRow(String cause, int failures, double sharePct,
                            double cumulativePct) {
    }

    public record Report(
            Stats stats, List<Row> rows, List<TrendMonth> trend,
            List<ParetoRow> pareto, String engine, String engineLabel,
            String methodNote, Settings settings) {
    }

    public record Detail(Row row, List<AlertItem> alerts,
                         List<RecentFailure> recentFailures,
                         String engine, String engineLabel,
                         String methodNote) {
    }

    public record RecentFailure(String woNo, LocalDateTime openedAt,
                                String status, String causeName) {
    }

    public record Settings(
            int criticalThreshold, int highThreshold,
            int mediumThreshold, boolean alertsEnabled,
            int sameModelFailureThreshold, int sameModelWindowDays,
            int alertCooldownDays) {
    }

    public record SettingsRequest(
            @Min(1) @Max(100) int criticalThreshold,
            @Min(1) @Max(100) int highThreshold,
            @Min(1) @Max(100) int mediumThreshold,
            boolean alertsEnabled,
            @Min(1) @Max(50) int sameModelFailureThreshold,
            @Min(7) @Max(365) int sameModelWindowDays,
            @Min(0) @Max(365) int alertCooldownDays) {
    }

    public record AlertItem(
            Long id, String alertType, String alertTypeLabel,
            Long equipmentId, String equipmentCode, String equipmentName,
            Long sourceEquipmentId, String sourceEquipmentCode,
            String sourceEquipmentName,
            String level, String levelLabel, int score,
            String title, String message, String status,
            String statusLabel, LocalDateTime createdAt,
            String acknowledgedByName, LocalDateTime acknowledgedAt,
            List<AlertLog> logs) {
    }

    /** لاگ ارسال ایمیل/پیامک هشدار از مسیر یادآوری موجود. */
    public record AlertLog(String recipientName, String channel,
                           String status, String destination,
                           LocalDateTime createdAt) {
    }

    public record ScanResult(int alertsCreated, int notificationsCreated,
                             int noticesSent, int skippedCooldown,
                             String message) {
    }
}
