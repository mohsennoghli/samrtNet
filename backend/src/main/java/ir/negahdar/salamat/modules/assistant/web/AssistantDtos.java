package ir.negahdar.salamat.modules.assistant.web;

import java.util.List;

/** DTOهای دستیار هوشمند فاز ۲ (چت). */
public final class AssistantDtos {

    private AssistantDtos() {
    }

    public record ChatRequest(String message) {
    }

    /** یک اقدام انجام‌شده که فرانت‌اند می‌تواند آن را به‌صورت دکمه نشان دهد. */
    public record ChatAction(
            String type, // work-order | equipment | report
            String label,
            Long workOrderId,
            Long equipmentId
    ) {
    }

    public record ChatResponse(String reply, List<ChatAction> actions) {
    }
}
