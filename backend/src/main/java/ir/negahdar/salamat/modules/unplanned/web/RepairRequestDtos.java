package ir.negahdar.salamat.modules.unplanned.web;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public final class RepairRequestDtos {

    private RepairRequestDtos() {
    }

    public record Create(
            @NotNull(message = "تجهیز الزامی است") Long equipmentId,
            @NotNull(message = "درخواست‌کننده الزامی است") Long requesterId,
            Long supervisorId,
            Long systemId,
            Long modeId,
            Long causeId,
            String severity,
            String description
    ) {
    }

    public record RejectRequest(String reason) {
    }

    public record Response(
            Long id, String requestNo,
            Long equipmentId, String equipmentName,
            Long requesterId, String requesterName,
            Long supervisorId,
            Long systemId, Long modeId, Long causeId,
            String severity, String description, String status,
            String rejectionReason,
            LocalDateTime createdAt
    ) {
    }
}
