package ir.negahdar.salamat.modules.planned.web;

import java.time.LocalDate;

/** فهرست برنامه‌های سرویس دوره‌ای (PM) با نام تجهیز */
public final class PmPlanDtos {

    private PmPlanDtos() {
    }

    public record Response(
            Long id,
            Long equipmentId, String equipmentName, String equipmentCode,
            String intervalType, Integer intervalValue,
            LocalDate nextDueDate, Integer nextDueMeter, boolean active
    ) {
    }

    public record GenerateResult(int created) {
    }
}
