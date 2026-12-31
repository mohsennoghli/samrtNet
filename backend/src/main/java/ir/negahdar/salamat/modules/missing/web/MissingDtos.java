package ir.negahdar.salamat.modules.missing.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** «دستگاه پیدا نشد» و UTL با گردش کار پیدا شدن/اسقاط (گام ۱۲). */
public final class MissingDtos {

    private MissingDtos() {
    }

    public record EquipmentOption(Long id, String code, String name,
                                  String model, String serialNo,
                                  String status, String locationName,
                                  String responsibleUserName) {
    }

    public record LocationOption(Long id, String name, Long parentId,
                                 String type) {
    }

    public record UserOption(Long id, String fullName, String roleName) {
    }

    public record Options(List<EquipmentOption> equipment,
                          List<LocationOption> locations,
                          List<UserOption> users) {
    }

    /** ثبت «پیدا نشد»: آخرین محل و تاریخ و مسئول جستجو و مهلت. */
    public record ReportMissing(
            @NotNull(message = "دستگاه پیدا‌نشده را انتخاب کنید")
            Long equipmentId,
            Long lastKnownLocationId,
            LocalDate lastSeenDate,
            @NotBlank(message = "شرح پیدا نشدن دستگاه الزامی است؛ آخرین بار کجا و چه زمانی دیده شد؟")
            @Size(max = 2000, message = "شرح پیدا نشدن حداکثر ۲۰۰۰ کاراکتر باشد")
            String description,
            Long searchResponsibleUserId,
            LocalDate searchDeadline) {
    }

    /** ثبت یک تلاش جستجو. */
    public record AddAttempt(
            @NotBlank(message = "روش جستجو را انتخاب کنید") String method,
            Long searchedLocationId,
            @Size(max = 300, message = "محل جستجو حداکثر ۳۰۰ کاراکتر باشد")
            String searchedPlace,
            @NotBlank(message = "نتیجه این تلاش جستجو الزامی است")
            @Size(max = 2000, message = "نتیجه جستجو حداکثر ۲۰۰۰ کاراکتر باشد")
            String resultNote) {
    }

    public record ExtendDeadline(
            @NotNull(message = "مهلت تازه جستجو الزامی است")
            LocalDate searchDeadline,
            @Size(max = 1000, message = "دلیل تمدید حداکثر ۱۰۰۰ کاراکتر باشد")
            String note) {
    }

    /** پیدا شدن دستگاه: محل جدید و وضعیت سلامت و برگشت به سرویس. */
    public record MarkFound(
            @NotNull(message = "محل پیدا شدن دستگاه را انتخاب کنید")
            Long foundLocationId,
            @NotBlank(message = "وضعیت سلامت دستگاه هنگام پیدا شدن را انتخاب کنید")
            String foundCondition,
            @Size(max = 2000, message = "توضیح پیدا شدن حداکثر ۲۰۰۰ کاراکتر باشد")
            String foundNote) {
    }

    /** UTL بعد از مهلت جستجو، با تأیید سرپرست نت. */
    public record MarkUtl(
            @NotBlank(message = "دلیل تأیید UTL الزامی است؛ جستجوها چه نتیجه‌ای داشت؟")
            @Size(max = 2000, message = "دلیل UTL حداکثر ۲۰۰۰ کاراکتر باشد")
            String note) {
    }

    public record ReopenSearch(
            @NotNull(message = "مهلت تازه جستجو الزامی است")
            LocalDate searchDeadline,
            @Size(max = 1000, message = "دلیل بازگشایی حداکثر ۱۰۰۰ کاراکتر باشد")
            String note) {
    }

    /** درخواست اسقاط و حذف از دارایی با دلیل؛ تأییدش با سرپرست است. */
    public record RequestDisposal(
            @NotNull(message = "دستگاه اسقاطی را انتخاب کنید")
            Long equipmentId,
            @NotBlank(message = "دلیل اسقاط را انتخاب کنید") String reason,
            @NotBlank(message = "شرح دلیل اسقاط الزامی است")
            @Size(max = 2000, message = "شرح اسقاط حداکثر ۲۰۰۰ کاراکتر باشد")
            String reasonNote) {
    }

    public record DecideDisposal(
            @Size(max = 2000, message = "توضیح تصمیم حداکثر ۲۰۰۰ کاراکتر باشد")
            String note) {
    }

    public record CaseItem(
            Long id, Long equipmentId, String equipmentCode,
            String equipmentName, String model, String serialNo,
            String categoryName, String equipmentStatus,
            String state, String stateLabel,
            String previousStatus,
            Long lastKnownLocationId, String lastKnownLocationName,
            LocalDate lastSeenDate,
            Long reportedById, String reportedByName,
            LocalDateTime reportedAt, String description,
            Long searchResponsibleId, String searchResponsibleName,
            LocalDate searchDeadline, Long daysLeft, boolean overdue,
            long daysMissing, long attemptCount,
            LocalDateTime foundAt, String foundByName,
            String foundLocationName, String foundCondition,
            String foundConditionLabel, String foundNote,
            LocalDateTime utlAt, String utlApprovedByName, String utlNote,
            String responsibleUserName) {
    }

    public record AttemptItem(Long id, Long caseId, String attemptedByName,
                              LocalDateTime attemptedAt, String method,
                              String methodLabel, String searchedLocationName,
                              String searchedPlace, String resultNote) {
    }

    public record HistoryItem(Long id, String eventType, String eventLabel,
                              String actorName, String note,
                              LocalDateTime createdAt) {
    }

    public record NoticeLog(Long id, String triggerKey,
                            String recipientName, String destination,
                            String channel, String status, String message,
                            LocalDateTime createdAt) {
    }

    public record CaseDetail(CaseItem missingCase,
                             List<AttemptItem> attempts,
                             List<HistoryItem> history,
                             List<NoticeLog> noticeLogs) {
    }

    public record DisposalItem(
            Long id, Long equipmentId, String equipmentCode,
            String equipmentName, String model, String serialNo,
            Long missingCaseId, String state, String stateLabel,
            String reason, String reasonLabel, String reasonNote,
            Long requestedById, String requestedByName,
            LocalDateTime requestedAt,
            String decidedByName, LocalDateTime decidedAt,
            String decisionNote) {
    }

    public record Report(long searching, long overdueSearches,
                         long dueInOneDay, long utl, long found,
                         long scrappedFromMissing,
                         long pendingDisposals, long approvedDisposals,
                         long rejectedDisposals, long totalCases,
                         List<CaseItem> alertList,
                         List<CaseItem> openList) {
    }

    public record NoticeSummary(int inAppCreated, int logsCreated,
                                List<NoticeLog> logs) {
    }

    public record NotifyResult(CaseItem missingCase, NoticeSummary notice) {
    }

    /** پنل پرونده دستگاه: پرونده باز و سابقه پیدا نشد و اسقاط. */
    public record EquipmentMissing(Long equipmentId, String equipmentStatus,
                                   CaseItem openCase,
                                   List<CaseItem> cases,
                                   List<DisposalItem> disposals) {
    }
}
