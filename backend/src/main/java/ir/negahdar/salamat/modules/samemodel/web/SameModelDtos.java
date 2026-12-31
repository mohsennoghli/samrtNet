package ir.negahdar.salamat.modules.samemodel.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** DTOهای اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳). */
public final class SameModelDtos {

    private SameModelDtos() {
    }

    /** کلید گروه هم‌مدل: سازنده + مدل + دسته. */
    public record GroupKey(
            Long manufacturerId,
            @NotBlank(message = "مدل دستگاه لازم است")
            @Size(max = 200, message = "مدل دستگاه حداکثر ۲۰۰ نویسه است")
            String model,
            Long categoryId
    ) {
    }

    public record StatusCount(String status, String statusLabel, long count) {
    }

    /** خلاصه یک گروه هم‌مدل برای فهرست گروه‌ها و گزارش. */
    public record GroupSummary(
            Long manufacturerId, String manufacturerName, String model,
            Long categoryId, String categoryName,
            int equipmentCount, List<String> locationNames,
            List<StatusCount> statusCounts,
            int pmOverdue, int pmDueSoon, int pmWithoutPlan,
            int openPmWorkOrders, int recentFailures90d,
            int totalFailures, BigDecimal partsCostTotal,
            LocalDateTime lastFailureAt
    ) {
    }

    /** یک دستگاه عضو گروه با وضعیت PM و خرابی و هزینه‌اش. */
    public record Member(
            Long equipmentId, String code, String name, String serialNo,
            String status, String statusLabel, String locationName,
            Long responsibleUserId, String responsibleName,
            Long pmPlanId, Integer pmIntervalDays, LocalDate pmNextDueDate,
            Long pmDaysLeft, String pmState, String pmStateLabel,
            String openPmWorkOrderNo, int failures12m,
            LocalDateTime lastFailureAt, BigDecimal partsCost
    ) {
    }

    /** خرابی اخیر یکی از دستگاه‌های گروه. */
    public record RecentFailure(
            Long workOrderId, String woNo, String equipmentCode,
            String equipmentName, String failureModeName,
            String failureCauseName, String status,
            LocalDateTime openedAt, BigDecimal partsCost
    ) {
    }

    /** سطر سابقه اقدام گروهی. */
    public record ActionItem(
            Long id, String actionType, String actionTypeLabel,
            Long manufacturerId, String manufacturerName, String model,
            Long categoryId, String categoryName, String title,
            String message, String summary, String equipmentCodes,
            int inAppCount, int noticeCount, String actorName,
            LocalDateTime createdAt
    ) {
    }

    /** لاگ ارسال ایمیل/پیامک هشدار گروهی. */
    public record NoticeLog(
            Long id, String triggerKey, String recipientName,
            String destination, String channel, String status,
            String message, LocalDateTime createdAt
    ) {
    }

    /** جزئیات گروه: اعضا، خرابی‌های اخیر، سابقه اقدام و لاگ هشدارها. */
    public record GroupDetail(
            GroupSummary summary, List<Member> members,
            List<RecentFailure> recentFailures,
            List<ActionItem> actions, List<NoticeLog> noticeLogs,
            String defaultAlertTitle, String defaultAlertMessage
    ) {
    }

    /** گروه هم‌مدل یک دستگاه برای پنل پرونده دستگاه. */
    public record EquipmentGroup(
            boolean hasGroup, GroupSummary summary, List<Member> peers
    ) {
    }

    public record PmPlanRequest(
            @NotNull(message = "گروه هم‌مدل لازم است") GroupKey group,
            @NotNull(message = "فاصله PM لازم است")
            @Min(value = 1, message = "فاصله PM دست‌کم ۱ روز است")
            @Max(value = 3650, message = "فاصله PM حداکثر ۳۶۵۰ روز است")
            Integer intervalDays,
            @NotNull(message = "تاریخ سررسید بعدی لازم است")
            LocalDate firstDueDate,
            boolean onlyWithoutPlan,
            List<Long> equipmentIds
    ) {
    }

    public record PmWorkOrdersRequest(
            @NotNull(message = "گروه هم‌مدل لازم است") GroupKey group,
            Long assignedToId,
            String priority,
            @Size(max = 500, message = "توضیح حداکثر ۵۰۰ نویسه است")
            String note,
            List<Long> equipmentIds
    ) {
    }

    public record AlertRequest(
            @NotNull(message = "گروه هم‌مدل لازم است") GroupKey group,
            @NotBlank(message = "عنوان هشدار لازم است")
            @Size(max = 300, message = "عنوان هشدار حداکثر ۳۰۰ نویسه است")
            String title,
            @NotBlank(message = "متن هشدار لازم است")
            @Size(max = 2000, message = "متن هشدار حداکثر ۲۰۰۰ نویسه است")
            String message,
            boolean includeSupervisors,
            List<Long> equipmentIds
    ) {
    }

    /** ردیف پیش‌نمایش اقدام گروهی: برای این دستگاه چه اتفاقی می‌افتد. */
    public record PreviewRow(
            Long equipmentId, String code, String name, String status,
            String statusLabel,
            String locationName, String action, String actionLabel,
            String reason
    ) {
    }

    public record Preview(
            GroupSummary summary, List<PreviewRow> rows,
            int willApply, int willSkip
    ) {
    }

    /** گیرنده هشدار گروهی در پیش‌نمایش ارسال. */
    public record Recipient(
            Long userId, String fullName, String roleName,
            boolean hasMobile, boolean hasEmail,
            List<String> equipmentCodes
    ) {
    }

    public record AlertPreview(
            GroupSummary summary, List<PreviewRow> rows,
            List<Recipient> recipients, int willApply, int willSkip
    ) {
    }

    /** نتیجه اجرای اقدام گروهی PM. */
    public record ActionResult(
            ActionItem action, List<PreviewRow> rows,
            int applied, int skipped, List<String> createdWorkOrderNos
    ) {
    }

    /** نتیجه ارسال هشدار گروهی با لاگ ارسال. */
    public record AlertResult(
            ActionItem action, List<PreviewRow> rows,
            int inAppCount, List<NoticeLog> noticeLogs
    ) {
    }

    /** گزارش گروهی هم‌مدل‌ها. */
    public record Report(
            int groupCount, int multiGroupCount, int equipmentInGroups,
            int pmOverdue, int pmDueSoon, int pmWithoutPlan,
            int recentFailures90d, BigDecimal partsCostTotal,
            List<GroupSummary> groups, List<ActionItem> recentActions
    ) {
    }

    /** گزینه‌های فرم اقدام گروهی: تکنسین‌ها برای ارجاع دستور کار PM. */
    public record Options(List<UserOption> technicians) {
    }

    public record UserOption(Long id, String fullName, String roleName) {
    }
}
