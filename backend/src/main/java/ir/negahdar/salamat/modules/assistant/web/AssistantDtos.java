package ir.negahdar.salamat.modules.assistant.web;

import java.time.LocalDateTime;
import java.util.List;

/** DTOهای دستیار هوشمند فاز ۲ (چت). */
public final class AssistantDtos {

    private AssistantDtos() {
    }

    public record ChatRequest(String message) {
    }

    /** یک اقدام انجام‌شده که فرانت‌اند می‌تواند آن را به‌صورت دکمه نشان دهد. */
    public record ChatAction(
            // work-order | repair-request | equipment | equipment-list | report
            // | users | confirm | cancel
            String type,
            String label,
            Long workOrderId,
            Long equipmentId,
            Long repairRequestId
    ) {
        public ChatAction(String type, String label, Long workOrderId, Long equipmentId) {
            this(type, label, workOrderId, equipmentId, null);
        }
    }

    public record ChatResponse(String reply, List<ChatAction> actions) {
    }

    /** یک سطر سابقه تغییر اقدام مهم دستیار (گام ۱۸)؛ بدون هیچ رمزی. */
    public record HistoryItem(
            Long id, String entityType, Long entityId, String entityLabel,
            String fieldName, String oldValue, String newValue,
            String summary, String actorName, LocalDateTime createdAt
    ) {
    }
}
