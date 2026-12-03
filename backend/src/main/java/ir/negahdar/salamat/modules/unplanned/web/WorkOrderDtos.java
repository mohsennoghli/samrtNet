package ir.negahdar.salamat.modules.unplanned.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class WorkOrderDtos {

    private WorkOrderDtos() {
    }

    public record StatusUpdate(
            @NotBlank(message = "وضعیت جدید الزامی است") String status
    ) {
    }

    /** ثبت نتیجه کار: ساعت کارکرد، تاریخ انجام، علت تأخیر و شرح نتیجه. */
    public record Complete(
            @NotNull(message = "ساعت کارکرد الزامی است")
            @DecimalMin(value = "0.0", inclusive = true, message = "ساعت کارکرد نمی‌تواند منفی باشد")
            BigDecimal laborHours,
            @NotNull(message = "تاریخ انجام الزامی است") LocalDateTime completedAt,
            String delayReason,
            String completionNotes
    ) {
    }

    public record Response(
            Long id, String woNo,
            Long equipmentId, String equipmentName,
            Long requestId,
            String type,
            Long assignedToId, String assignedToName,
            Long supervisorId,
            Long failureModeId, Long failureCauseId,
            String priority, String status,
            BigDecimal downtimeHours, BigDecimal laborHours,
            LocalDateTime openedAt, LocalDateTime closedAt,
            LocalDateTime completedAt, String delayReason, String completionNotes
    ) {
    }
}
