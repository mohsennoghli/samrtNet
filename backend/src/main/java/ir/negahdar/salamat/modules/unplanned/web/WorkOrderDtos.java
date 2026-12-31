package ir.negahdar.salamat.modules.unplanned.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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

    /**
     * یک عملیات ثبت‌شده روی گوشی در حالت آفلاین (گام ۵).
     * action یکی از START (شروع کار)، COMPLETE (اتمام با ساعت کار و شرح)
     * یا STATUS (تغییر وضعیت، مثل «در انتظار قطعه») است.
     * clientOpId روی گوشی ساخته می‌شود تا ارسال دوباره، دوباره اعمال نشود.
     * baseStatus وضعیتی است که گوشی هنگام ثبت می‌دید؛ برای پیام تعارض روشن‌تر.
     */
    public record SyncOperation(
            @NotBlank(message = "شناسه عملیات آفلاین الزامی است")
            @Size(max = 80, message = "شناسه عملیات آفلاین بیش از حد بلند است")
            String clientOpId,
            @NotNull(message = "شناسه دستور کار الزامی است") Long workOrderId,
            @NotBlank(message = "نوع عملیات آفلاین الزامی است") String action,
            String baseStatus,
            String targetStatus,
            LocalDateTime occurredAt,
            BigDecimal laborHours,
            LocalDateTime completedAt,
            String delayReason,
            String completionNotes
    ) {
    }

    /** دسته عملیات صف آفلاین گوشی، به همان ترتیبی که روی گوشی ثبت شده‌اند. */
    public record SyncRequest(
            @NotNull(message = "فهرست عملیات همگام‌سازی الزامی است")
            @Size(max = 100, message = "در هر همگام‌سازی حداکثر ۱۰۰ عملیات می‌توان فرستاد")
            List<@Valid SyncOperation> operations
    ) {
    }

    /**
     * نتیجه هر عملیات: APPLIED (اعمال شد)، ALREADY_APPLIED (قبلاً اعمال شده بود)،
     * CONFLICT (با وضعیت فعلی سرور نمی‌خواند؛ ثبت گوشی نگه داشته می‌شود) یا
     * REJECTED (داده نامعتبر/دستور کار ناموجود). message فارسی و روشن است.
     */
    public record SyncResult(
            String clientOpId,
            Long workOrderId,
            String outcome,
            String message,
            String serverStatus,
            Response workOrder
    ) {
    }

    public record SyncResponse(List<SyncResult> results) {
    }

    /**
     * تصمیم بخش درخواست‌کننده درباره تحویل کار انجام‌شده (گام ۶):
     * decision یکی از APPROVED (تأیید تحویل و بستن) یا REJECTED (رد با
     * دلیل و برگشت برای اصلاح) است. امضای دستی تصویر PNG روی canvas است
     * (data URL)؛ در تأیید الزامی و در رد اختیاری است. دلیل در رد الزامی است.
     */
    public record AcceptanceRequest(
            @NotBlank(message = "تصمیم تأیید یا رد تحویل الزامی است") String decision,
            @NotBlank(message = "نام تأییدکننده الزامی است")
            @Size(max = 200, message = "نام تأییدکننده بیش از حد بلند است") String signerName,
            @Size(max = 2000, message = "دلیل یا توضیح بیش از حد بلند است") String reason,
            String signatureImage
    ) {
    }

    /** یک سطر سابقه تأیید/رد تحویل، همراه تصویر امضا و تاریخ تصمیم. */
    public record AcceptanceResponse(
            Long id, String decision,
            Long decidedById, String decidedByName, String signerName,
            String reason, String signatureImage, LocalDateTime decidedAt
    ) {
    }

    public record Response(
            Long id, String woNo,
            Long equipmentId, String equipmentName,
            Long requestId, Long requesterId, String requesterName,
            String type,
            Long assignedToId, String assignedToName,
            Long supervisorId, String supervisorName,
            Long failureModeId, Long failureCauseId,
            String priority, String status,
            BigDecimal downtimeHours, BigDecimal laborHours,
            LocalDateTime openedAt, LocalDateTime closedAt,
            LocalDateTime completedAt, String delayReason, String completionNotes,
            List<AcceptanceResponse> acceptances
    ) {
    }
}
