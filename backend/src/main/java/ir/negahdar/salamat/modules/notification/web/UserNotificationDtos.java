package ir.negahdar.salamat.modules.notification.web;

import java.time.LocalDateTime;
import java.util.List;

public final class UserNotificationDtos {

    private UserNotificationDtos() {
    }

    public record Response(
            Long id, String title, String message, Long workOrderId, Long recallId,
            Long serviceContractId, Long equipmentId, Long loanerAssignmentId,
            Long missingCaseId, Long groupActionId, Long partId,
            boolean read, LocalDateTime createdAt
    ) {
    }

    /** فهرست اعلان‌های کاربر جاری و شمار خوانده‌نشده‌ها برای نشان زنگوله. */
    public record Listing(List<Response> items, long unreadCount) {
    }
}
