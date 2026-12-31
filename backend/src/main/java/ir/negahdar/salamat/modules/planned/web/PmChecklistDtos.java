package ir.negahdar.salamat.modules.planned.web;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** قالب و اجرای چک‌لیست PM تصویری مرحله‌ای (گام ۷). */
public final class PmChecklistDtos {

    private PmChecklistDtos() {
    }

    public record StepRequest(
            Long id,
            String title,
            String description,
            String resultType,
            String unit,
            BigDecimal minValue,
            BigDecimal maxValue,
            Boolean photoRequired) {
    }

    public record TemplateRequest(
            String name,
            Long categoryId,
            String model,
            String description,
            Boolean active,
            List<StepRequest> steps) {
    }

    public record StepResponse(
            Long id,
            int sortOrder,
            String title,
            String description,
            String resultType,
            String unit,
            BigDecimal minValue,
            BigDecimal maxValue,
            boolean photoRequired,
            List<Long> guidePhotoIds) {
    }

    public record TemplateResponse(
            Long id,
            String name,
            Long categoryId,
            String categoryName,
            String model,
            String description,
            boolean active,
            boolean canManage,
            List<StepResponse> steps) {
    }

    public record StartRequest(
            Long templateId,
            Long equipmentId,
            Long workOrderId) {
    }

    public record RecordRequest(
            Boolean passed,
            BigDecimal measuredValue,
            String textValue,
            String note) {
    }

    public record CompleteRequest(String notes) {
    }

    public record StepResultResponse(
            Long id,
            Long templateStepId,
            int sortOrder,
            String title,
            String description,
            String resultType,
            String unit,
            BigDecimal minValue,
            BigDecimal maxValue,
            boolean photoRequired,
            List<Long> guidePhotoIds,
            String outcome,
            Boolean passed,
            BigDecimal measuredValue,
            String textValue,
            String note,
            boolean warning,
            String recordedByName,
            LocalDateTime recordedAt,
            List<Long> photoIds,
            Long correctiveWorkOrderId,
            String correctiveWorkOrderNo) {
    }

    public record ExecutionResponse(
            Long id,
            Long templateId,
            String templateName,
            Long equipmentId,
            String equipmentName,
            String equipmentCode,
            Long workOrderId,
            String workOrderNo,
            String status,
            String performedByName,
            LocalDateTime startedAt,
            LocalDateTime completedAt,
            String notes,
            int totalSteps,
            int recordedCount,
            int issueCount,
            boolean canExecute,
            List<StepResultResponse> steps) {
    }
}
