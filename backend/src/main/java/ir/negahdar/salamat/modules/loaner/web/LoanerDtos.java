package ir.negahdar.salamat.modules.loaner.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * دستگاه جایگزین (Loaner) و جابه‌جایی بین بخش‌ها (گام ۱۱): استخر
 * جایگزین با وضعیت موجود/در استفاده، تحویل به بخش هنگام تعمیر با
 * تحویل‌گیرنده و امضا و برگشت با وضعیت سلامت، جابه‌جایی با دلیل و
 * مبدأ/مقصد و مسئول و سابقه کامل، و هشدار برگشت‌نشده و معوق.
 */
public final class LoanerDtos {

    private LoanerDtos() {
    }

    /** ثبت یک دستگاه موجود در استخر جایگزین و محل استقرار اصلی آن. */
    public record RegisterLoaner(
            @NotNull(message = "دستگاه جایگزین را انتخاب کنید") Long equipmentId,
            @NotNull(message = "محل استقرار اصلی دستگاه جایگزین را انتخاب کنید")
            Long homeLocationId
    ) {
    }

    /** تحویل دستگاه جایگزین به بخش هنگام تعمیر دستگاه اصلی. */
    public record Deliver(
            @NotNull(message = "دستگاه اصلی در حال تعمیر را انتخاب کنید")
            Long brokenEquipmentId,
            @NotNull(message = "دستگاه جایگزین را انتخاب کنید")
            Long loanerEquipmentId,
            Long workOrderId,
            @NotNull(message = "بخش تحویل‌گیرنده را انتخاب کنید")
            Long departmentLocationId,
            @NotNull(message = "تاریخ برگشت مورد انتظار الزامی است")
            LocalDate expectedReturnDate,
            Long receiverUserId,
            @NotBlank(message = "نام تحویل‌گیرنده بخش الزامی است")
            @Size(max = 200, message = "نام تحویل‌گیرنده حداکثر ۲۰۰ کاراکتر باشد")
            String receiverName,
            String receiverSignature,
            String handoverNote
    ) {
    }

    /** برگشت دستگاه جایگزین به استخر با وضعیت سلامت و امضا. */
    public record ReturnLoaner(
            @NotBlank(message = "وضعیت سلامت دستگاه هنگام برگشت را انتخاب کنید")
            String returnCondition,
            @NotBlank(message = "نام تحویل‌گیرنده برگشت الزامی است")
            @Size(max = 200, message = "نام تحویل‌گیرنده حداکثر ۲۰۰ کاراکتر باشد")
            String returnReceiverName,
            String returnSignature,
            String returnNote
    ) {
    }

    /** تمدید تاریخ برگشت مورد انتظار وقتی تعمیر دستگاه اصلی طول کشید. */
    public record ExtendReturn(
            @NotNull(message = "تاریخ برگشت تازه الزامی است")
            LocalDate expectedReturnDate,
            String note
    ) {
    }

    /** جابه‌جایی دستگاه بین بخش‌ها با دلیل و مسئول. */
    public record TransferCreate(
            @NotNull(message = "دستگاه را انتخاب کنید") Long equipmentId,
            @NotNull(message = "بخش مقصد را انتخاب کنید") Long toLocationId,
            @NotBlank(message = "دلیل جابه‌جایی را انتخاب کنید") String reason,
            String reasonNote,
            Long responsibleUserId,
            @Size(max = 200, message = "نام تحویل‌گیرنده حداکثر ۲۰۰ کاراکتر باشد")
            String receiverName
    ) {
    }

    /** یک دستگاه استخر جایگزین با وضعیت موجود/در استفاده/خارج از سرویس. */
    public record PoolItem(
            Long equipmentId, String equipmentCode, String equipmentName,
            String model, String serialNo, String categoryName,
            String status, String state, String stateLabel,
            String currentLocationName, String homeLocationName,
            String responsibleUserName,
            Long openAssignmentId, String loanerForEquipmentCode,
            String loanerForEquipmentName, String departmentName,
            String receiverName, LocalDateTime assignedAt,
            LocalDate expectedReturnDate, Long daysLeft, boolean overdue,
            long totalAssignments
    ) {
    }

    /** یک تحویل جایگزین، باز (در استفاده/معوق) یا برگشته. */
    public record AssignmentItem(
            Long id,
            Long brokenEquipmentId, String brokenEquipmentCode,
            String brokenEquipmentName,
            Long loanerEquipmentId, String loanerEquipmentCode,
            String loanerEquipmentName,
            Long workOrderId, String workOrderNo,
            Long departmentLocationId, String departmentName,
            LocalDateTime assignedAt, LocalDate expectedReturnDate,
            Long daysLeft, boolean overdue,
            String state, String stateLabel,
            String deliveredByName, Long receiverUserId, String receiverName,
            String receiverSignature, String handoverNote,
            LocalDateTime returnedAt, String returnedByName,
            String returnReceiverName, String returnSignature,
            String returnCondition, String returnConditionLabel,
            String returnNote, Long durationDays
    ) {
    }

    /** یک جابه‌جایی دستگاه بین بخش‌ها. */
    public record TransferItem(
            Long id, Long equipmentId, String equipmentCode,
            String equipmentName,
            Long fromLocationId, String fromLocationName,
            Long toLocationId, String toLocationName,
            String reason, String reasonLabel, String reasonNote,
            Long responsibleUserId, String responsibleUserName,
            String receiverName, Long loanerAssignmentId,
            LocalDateTime transferredAt
    ) {
    }

    /** گزارش استخر جایگزین و جابه‌جایی‌ها. */
    public record Report(
            long poolTotal, long available, long inUse, long outOfService,
            long openAssignments, long overdueAssignments,
            long dueInOneDay, long returnedAssignments,
            long damagedReturns, long transfersTotal,
            List<AssignmentItem> overdueList,
            List<AssignmentItem> openList
    ) {
    }

    /** جزئیات یک تحویل جایگزین با لاگ هشدارهای برگشت آن. */
    public record AssignmentDetail(
            AssignmentItem assignment, List<NoticeLog> noticeLogs
    ) {
    }

    public record NoticeLog(
            Long id, String triggerKey, String recipientName,
            String destination, String channel, String status,
            String message, LocalDateTime createdAt
    ) {
    }

    public record NoticeSummary(
            int inAppCreated, int logsCreated, List<NoticeLog> logs
    ) {
    }

    public record NotifyResult(
            AssignmentItem assignment, NoticeSummary notice
    ) {
    }

    /** پنل جایگزین و جابه‌جایی در پرونده یک دستگاه. */
    public record EquipmentLoaner(
            Long equipmentId, boolean loaner, String state, String stateLabel,
            String homeLocationName, String currentLocationName,
            AssignmentItem openAsLoaner, AssignmentItem openAsBroken,
            List<AssignmentItem> asLoanerHistory,
            List<AssignmentItem> asBrokenHistory,
            List<TransferItem> transfers
    ) {
    }

    public record Options(
            List<EquipmentOption> equipment,
            List<LocationOption> locations,
            List<UserOption> users,
            List<WorkOrderOption> workOrders
    ) {
    }

    public record EquipmentOption(
            Long id, String code, String name, String model,
            String serialNo, String status, String locationName,
            boolean loaner, String loanerState
    ) {
    }

    public record LocationOption(Long id, String name, Long parentId,
                                 String type) {
    }

    public record UserOption(Long id, String fullName, String roleName) {
    }

    public record WorkOrderOption(
            Long id, String woNo, Long equipmentId, String equipmentCode,
            String equipmentName, String status
    ) {
    }
}
