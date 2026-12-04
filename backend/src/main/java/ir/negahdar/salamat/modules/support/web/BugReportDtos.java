package ir.negahdar.salamat.modules.support.web;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.List;

public final class BugReportDtos {

    private BugReportDtos() {
    }

    public record Create(
            @NotBlank(message = "عنوان اشکال الزامی است") String title,
            @NotBlank(message = "بخش الزامی است") String section,
            String severity,
            String description
    ) {
    }

    public record ReplyRequest(
            @NotBlank(message = "متن پاسخ الزامی است") String message
    ) {
    }

    public record StatusRequest(
            @NotBlank(message = "وضعیت الزامی است") String status
    ) {
    }

    public record ReplyResponse(
            Long id, String authorName, boolean isAdmin, String text, LocalDateTime createdAt
    ) {
    }

    public record Response(
            Long id, String title, String section,
            String severity, String description,
            Long reporterId, String reporterName,
            String status,
            LocalDateTime createdAt, LocalDateTime updatedAt,
            List<ReplyResponse> replies
    ) {
    }
}
