package ir.negahdar.salamat.modules.contract.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** DTOهای فراخوان دستگاه و قطعه (گام ۹). */
public final class RecallDtos {

    private RecallDtos() {
    }

    /**
     * معیار مشمول فراخوان: سازنده، مدل، سریال‌های مشخص، بازه سریال،
     * قطعه انبار و دستگاه‌های دستی. دست‌کم یکی باید پر باشد؛ معیارهای
     * پرشده با هم «و» می‌شوند و دستگاه‌های دستی به نتیجه اضافه می‌شوند.
     */
    public record Criteria(
            Long manufacturerId,
            @Size(max = 200, message = "مدل حداکثر ۲۰۰ کاراکتر باشد") String model,
            String serialNos,
            @Size(max = 200, message = "سریال شروع بازه حداکثر ۲۰۰ کاراکتر باشد")
            String serialFrom,
            @Size(max = 200, message = "سریال پایان بازه حداکثر ۲۰۰ کاراکتر باشد")
            String serialTo,
            Long partId,
            @Size(max = 300, message = "نام قطعه مشمول حداکثر ۳۰۰ کاراکتر باشد")
            String affectedPartName,
            List<Long> equipmentIds
    ) {
    }

    /** ثبت فراخوان تازه؛ دستگاه‌های مشمول خودکار تطبیق و اطلاع‌رسانی می‌شوند. */
    public record Create(
            @NotBlank(message = "شماره اطلاعیه فراخوان الزامی است")
            @Size(max = 100, message = "شماره اطلاعیه حداکثر ۱۰۰ کاراکتر باشد")
            String referenceNo,
            @NotBlank(message = "منبع فراخوان الزامی است") String sourceType,
            @Size(max = 200, message = "توضیح منبع حداکثر ۲۰۰ کاراکتر باشد")
            String source,
            @NotBlank(message = "عنوان فراخوان الزامی است")
            @Size(max = 500, message = "عنوان فراخوان حداکثر ۵۰۰ کاراکتر باشد")
            String title,
            String description,
            @NotBlank(message = "شدت خطر الزامی است") String severity,
            @NotBlank(message = "اقدام لازم الزامی است") String requiredAction,
            LocalDate issuedDate,
            @NotNull(message = "مهلت انجام اقدام الزامی است") LocalDate deadline,
            @NotNull(message = "معیار دستگاه یا قطعه مشمول الزامی است")
            Criteria criteria
    ) {
    }

    /** ویرایش مشخصات فراخوان (معیار مشمول عوض نمی‌شود؛ تطبیق دوباره جداست). */
    public record Update(
            @NotBlank(message = "شماره اطلاعیه فراخوان الزامی است")
            @Size(max = 100, message = "شماره اطلاعیه حداکثر ۱۰۰ کاراکتر باشد")
            String referenceNo,
            @NotBlank(message = "منبع فراخوان الزامی است") String sourceType,
            @Size(max = 200, message = "توضیح منبع حداکثر ۲۰۰ کاراکتر باشد")
            String source,
            @NotBlank(message = "عنوان فراخوان الزامی است")
            @Size(max = 500, message = "عنوان فراخوان حداکثر ۵۰۰ کاراکتر باشد")
            String title,
            String description,
            @NotBlank(message = "شدت خطر الزامی است") String severity,
            @NotBlank(message = "اقدام لازم الزامی است") String requiredAction,
            LocalDate issuedDate,
            @NotNull(message = "مهلت انجام اقدام الزامی است") LocalDate deadline
    ) {
    }

    /** یک دستگاه در پیش‌نمایش تطبیق، با دلیل مشمول شدن. */
    public record MatchItem(
            Long equipmentId, String equipmentCode, String equipmentName,
            String model, String serialNo, String locationName,
            String responsibleUserName, String equipmentStatus,
            String matchReason
    ) {
    }

    public record Preview(List<MatchItem> matches, String summary) {
    }

    /** سابقه تغییر وضعیت اقدام روی یک دستگاه مشمول. */
    public record HistoryItem(
            Long id, String actionStatus, String actionStatusLabel,
            String changedByName, LocalDateTime changedAt, String note
    ) {
    }

    /** یک دستگاه مشمول با وضعیت اقدام، مسئول و تاریخ‌ها. */
    public record EquipmentItem(
            Long id, Long equipmentId, String equipmentCode,
            String equipmentName, String model, String serialNo,
            String locationName, String equipmentStatus,
            String actionStatus, String actionStatusLabel,
            Long responsibleUserId, String responsibleUserName,
            String matchReason, LocalDateTime identifiedAt,
            LocalDateTime statusChangedAt, String statusChangedByName,
            String note, Long workOrderId, List<HistoryItem> history
    ) {
    }

    /** خلاصه اطلاع‌رسانی انجام‌شده هنگام ثبت/ارسال دوباره فراخوان. */
    public record NoticeSummary(
            int inAppCount, int emailSmsLogCount,
            Map<String, Long> logStatusCounts, String summary
    ) {
    }

    /** فراخوان در فهرست، با شمار دستگاه‌های مشمول به تفکیک وضعیت اقدام. */
    public record Summary(
            Long id, String referenceNo, String sourceType, String sourceTypeLabel,
            String source, Long manufacturerId, String manufacturerName,
            String model, String serialNos, String serialFrom, String serialTo,
            Long partId, String partName, String affectedPartName,
            String title, String description, String severity, String severityLabel,
            String requiredAction, LocalDateTime issuedAt, LocalDate deadline,
            String status, String statusLabel, boolean overdue, Long daysLeft,
            int equipmentCount, int identifiedCount, int outOfServiceCount,
            int correctedCount, int returnedCount, int pendingCount,
            String createdByName, LocalDateTime createdAt,
            String closedByName, LocalDateTime closedAt, String closeNote
    ) {
    }

    /** جزئیات فراخوان: خلاصه + دستگاه‌های مشمول + لاگ اطلاع‌رسانی. */
    public record Detail(
            Summary recall, List<EquipmentItem> equipment,
            List<NoticeLog> noticeLogs, boolean canManage
    ) {
    }

    public record NoticeLog(
            Long id, String triggerKey, String recipientName,
            String destination, String channel, String status,
            String errorMessage, LocalDateTime createdAt
    ) {
    }

    /** پاسخ ثبت فراخوان: جزئیات + نتیجه اطلاع‌رسانی به مسئولان و سرپرست. */
    public record CreateResult(Detail detail, NoticeSummary notice) {
    }

    /** تغییر وضعیت اقدام روی یک دستگاه مشمول (مسئول همان دستگاه یا سرپرست). */
    public record ActionUpdate(
            @NotBlank(message = "وضعیت اقدام الزامی است") String actionStatus,
            Long responsibleUserId,
            String note
    ) {
    }

    /** افزودن دستی یک دستگاه به فراخوان باز. */
    public record AddEquipment(
            @NotNull(message = "دستگاه الزامی است") Long equipmentId,
            Long responsibleUserId
    ) {
    }

    public record CloseRequest(String note) {
    }

    /** گزارش فراخوان‌ها: باز، معوق، به تفکیک شدت/منبع/وضعیت اقدام. */
    public record Report(
            long totalRecalls, long openRecalls, long closedRecalls,
            long overdueOpenRecalls, long dueWithin7Days,
            long pendingEquipment, long outOfServiceEquipment,
            Map<String, Long> openBySeverity,
            Map<String, Long> openBySource,
            Map<String, Long> equipmentByActionStatus,
            List<Summary> openList, List<Summary> overdueList
    ) {
    }

    /** گزینه‌های فرم ثبت فراخوان، همه در یک پاسخ. */
    public record Options(
            List<ManufacturerOption> manufacturers,
            List<PartOption> parts,
            List<UserOption> users,
            List<EquipmentOption> equipment
    ) {
    }

    public record ManufacturerOption(Long id, String name, String country) {
    }

    public record PartOption(Long id, String code, String name, int currentStock) {
    }

    public record UserOption(Long id, String fullName, String roleName) {
    }

    public record EquipmentOption(
            Long id, String code, String name, String model,
            String serialNo, String status
    ) {
    }

    /** فراخوان‌های یک دستگاه برای پنل پرونده دستگاه. */
    public record EquipmentRecalls(
            Long equipmentId, int openCount, int openPendingCount,
            String highestOpenSeverity, List<EquipmentRecallItem> items
    ) {
    }

    public record EquipmentRecallItem(
            Long recallId, Long itemId, String referenceNo, String title,
            String severity, String severityLabel, String sourceTypeLabel,
            LocalDate deadline, boolean overdue, String recallStatus,
            String actionStatus, String actionStatusLabel,
            String requiredAction, String responsibleUserName,
            LocalDateTime statusChangedAt
    ) {
    }
}
