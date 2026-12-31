package ir.negahdar.salamat.modules.reports.web;

import java.util.Map;

/** DTOهای گزارش‌های اعتباربخشی */
public final class ReportDtos {

    private ReportDtos() {
    }

    /** بسته یک‌جای آمار اعتباربخشی */
    public record AccreditationPack(
            long equipmentTotal,
            Map<String, Long> equipmentByStatus,
            Map<String, Long> riskClassCounts,
            Map<String, Long> deviceRiskClassCounts,
            Map<String, Long> aemDecisionCounts,
            Map<String, Long> calibrationResults,
            long pmTotal,
            long pmOverdue,
            long pmDueIn30Days,
            long openRecalls,
            long contractsExpiringIn90Days,
            Map<String, Long> openWorkOrdersByStatus
    ) {
    }
}
