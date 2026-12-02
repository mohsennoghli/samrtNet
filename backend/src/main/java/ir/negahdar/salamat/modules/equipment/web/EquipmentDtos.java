package ir.negahdar.salamat.modules.equipment.web;

import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public final class EquipmentDtos {

    private EquipmentDtos() {
    }

    public record Create(
            @NotBlank(message = "نام تجهیز الزامی است") String name,
            @NotNull(message = "دسته‌بندی الزامی است") Long categoryId,
            Long manufacturerId,
            String model,
            String serialNo,
            String udi,
            Long locationId,
            Long responsibleUserId,
            LocalDate purchaseDate,
            LocalDate warrantyEnd
    ) {
    }

    public record Update(
            String name,
            Long categoryId,
            Long manufacturerId,
            String model,
            String serialNo,
            String udi,
            Long locationId,
            Long responsibleUserId,
            EquipmentStatus status,
            LocalDate purchaseDate,
            LocalDate warrantyEnd
    ) {
    }

    public record Response(
            Long id, String code, String name,
            Long categoryId, String categoryName,
            Long manufacturerId, String manufacturerName,
            String model, String serialNo, String udi,
            Long locationId, String locationName,
            Long responsibleUserId, String responsibleUserName,
            EquipmentStatus status,
            LocalDate purchaseDate, LocalDate warrantyEnd
    ) {
    }

    public record DocumentDto(Long id, String docType, String filePath, LocalDate expiryDate) {
    }

    public record StatusHistoryDto(Long id, EquipmentStatus status, Long changedById,
                                   String changedAt, String note) {
    }

    public record WorkOrderSummaryDto(Long id, String woNo, String type, String status,
                                      String priority, String openedAt, String closedAt) {
    }

    public record CalibrationSummaryDto(Long id, String performedAt, LocalDate nextDueDate,
                                        String result, String measuredValue, String tolerance) {
    }

    public record PmPlanSummaryDto(Long id, String intervalType, Integer intervalValue,
                                   LocalDate nextDueDate, Integer nextDueMeter, boolean active) {
    }

    /** پرونده کامل تجهیز: همه اطلاعات تجهیز در یک پاسخ */
    public record CompleteRecord(
            Response equipment,
            List<DocumentDto> documents,
            List<StatusHistoryDto> statusHistory,
            List<WorkOrderSummaryDto> workOrders,
            List<CalibrationSummaryDto> calibrations,
            List<PmPlanSummaryDto> pmPlans
    ) {
    }
}
