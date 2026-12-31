package ir.negahdar.salamat.modules.dashboard.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** آمار خواندنی داشبورد (فقط شمارنده؛ بدون جدول جدید) */
public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record Stats(
            long equipmentTotal,
            long openWorkOrders,
            long overduePmPlans,
            long calibrationsDueSoon,
            long newRepairRequests,
            // هشدار پیدا‌نشده و UTL داشبورد (گام ۱۲)
            long missingSearching,
            long missingOverdueSearches,
            long utlEquipment,
            long pendingDisposals
    ) {
    }

    // ---------- داشبورد مدیر (گام ۱۶) ----------

    /** گزینه فیلتر بخش/دسته با تعداد دستگاه‌های آن. */
    public record Option(Long id, String name, long equipmentCount) {
    }

    public record Options(List<Option> locations, List<Option> categories) {
    }

    /**
     * KPIهای داشبورد مدیر. عددهای «الان» (وضعیت دستگاه، دستور کار باز،
     * درخواست در انتظار، PM معوق) وضعیت امروزند و بقیه برای بازه
     * انتخاب‌شده حساب می‌شوند؛ تعریف هر کدام کنار عدد در رابط کاربری
     * و شیت «تعریف شاخص‌ها»ی اکسل نوشته شده است.
     */
    public record Kpis(
            long equipmentTotal,
            long activeEquipment,
            long inRepairEquipment,
            long outOfServiceEquipment,
            long scrappedEquipment,
            long openWorkOrders,
            long overdueWorkOrders,
            long pendingRepairRequests,
            long pmCompleted,
            long pmOnTime,
            Double pmOnTimePct,
            long overduePmPlans,
            Double avgResponseHours,
            long responseSamples,
            Double avgCompletionHours,
            long completionSamples,
            long failures,
            double downtimeHours,
            Double uptimePct,
            BigDecimal partsCost,
            BigDecimal laborCost,
            BigDecimal contractCost,
            BigDecimal totalCost
    ) {
    }

    /** ردیف پارتو خرابی‌ها با درصد و درصد تجمعی. */
    public record ParetoRow(
            String key,
            String label,
            long count,
            double pct,
            double cumulativePct,
            double downtimeHours,
            BigDecimal workOrderCost
    ) {
    }

    /**
     * قابلیت اطمینان یک گروه (کل، دسته، بخش یا دستگاه): MTBF و MTTR
     * و آپ‌تایم. وقتی نمونه کم است (کمتر از دو خرابی برای MTBF یا
     * کمتر از دو زمان خواب ثبت‌شده برای MTTR) مقدار null و
     * sufficientData=false است تا عدد جعلی ساخته نشود.
     */
    public record ReliabilityRow(
            String key,
            String label,
            long equipmentCount,
            long failures,
            double downtimeHours,
            Double mtbfHours,
            Double mttrHours,
            long mttrSamples,
            Double uptimePct,
            boolean sufficientData
    ) {
    }

    /** هزینه دوره یک بخش یا دسته: قطعات خالص + اجرت + سهم قرارداد. */
    public record CostRow(
            String key,
            String label,
            long equipmentCount,
            long failures,
            BigDecimal partsCost,
            BigDecimal laborCost,
            BigDecimal contractCost,
            BigDecimal totalCost,
            double sharePct
    ) {
    }

    /** روند یک ماه شمسی داخل بازه. */
    public record TrendRow(
            String label,
            LocalDate from,
            LocalDate to,
            long failures,
            long pmCompleted,
            double downtimeHours,
            BigDecimal partsCost,
            BigDecimal laborCost,
            BigDecimal contractCost,
            BigDecimal totalCost
    ) {
    }

    /** دستور کار تعمیری دوره برای کلیک روی ردیف پارتو و دیدن فهرست مرتبط. */
    public record FailureWorkOrder(
            Long id,
            String woNo,
            Long equipmentId,
            String equipmentCode,
            String equipmentName,
            String locationName,
            String categoryName,
            String causeKey,
            String causeLabel,
            String modeKey,
            String modeLabel,
            String systemKey,
            String systemLabel,
            String status,
            LocalDateTime openedAt,
            LocalDateTime completedAt,
            Double downtimeHours,
            BigDecimal workOrderCost
    ) {
    }

    public record Manager(
            LocalDate from,
            LocalDate to,
            long periodDays,
            Kpis kpis,
            List<ParetoRow> paretoByCause,
            List<ParetoRow> paretoByMode,
            List<ParetoRow> paretoBySystem,
            ReliabilityRow reliabilityOverall,
            List<ReliabilityRow> reliabilityByCategory,
            List<ReliabilityRow> reliabilityByLocation,
            List<ReliabilityRow> topFailureDevices,
            List<CostRow> costByLocation,
            List<CostRow> costByCategory,
            List<TrendRow> trend,
            List<FailureWorkOrder> failureWorkOrders,
            List<String> notes
    ) {
    }
}
