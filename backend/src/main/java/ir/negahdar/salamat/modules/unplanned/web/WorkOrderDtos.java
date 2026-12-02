package ir.negahdar.salamat.modules.unplanned.web;

import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class WorkOrderDtos {

    private WorkOrderDtos() {
    }

    public record StatusUpdate(
            @NotBlank(message = "وضعیت جدید الزامی است") String status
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
            LocalDateTime openedAt, LocalDateTime closedAt
    ) {
    }
}
