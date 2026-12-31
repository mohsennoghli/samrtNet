package ir.negahdar.salamat.modules.reports.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** DTOهای گزارش‌های اعتباربخشی */
public final class ReportDtos {

    private ReportDtos() {
    }

    /** بسته یک‌جای آمار اعتباربخشی (خلاصه قدیمی؛ دستیار چتی هم می‌خواند) */
    public record AccreditationPack(
            long equipmentTotal,
            Map<String, Long> equipmentByStatus,
            Map<String, Long> riskClassCounts,
            Map<String, Long> deviceRiskClassCounts,
            Map<String, Long> aemDecisionCounts,
            Map<String, Long> calibrationResults,
            long pmTotal,
            long pmOverdue,
            long pmDueIn30Days,
            long openRecalls,
            long contractsExpiringIn90Days,
            Map<String, Long> openWorkOrdersByStatus
    ) {
    }

    /** نام بیمارستان و واحد روی سربرگ بسته اسناد (گام ۱۷). */
    public record Settings(String hospitalName, String unitName,
                           boolean canEdit) {
    }

    public record SettingsRequest(String hospitalName, String unitName) {
    }

    /** گزینه فیلتر بخش/دسته با تعداد دستگاه همان بخش/دسته. */
    public record Option(Long id, String name, long equipmentCount) {
    }

    public record Options(List<Option> locations, List<Option> categories,
                          Settings settings) {
    }

    /** شاخص خلاصه برای بازرس، با تعریف شفاف کنار عدد. */
    public record Indicator(String key, String label, String value,
                            String definition, boolean alert) {
    }

    /**
     * یک مورد چک‌لیست آمادگی اعتباربخشی: وضعیت کامل/ناقص/معوق، شمارش
     * سالم و مسئله‌دار، چند نمونه مسئله و مسیر صفحه اصلاح در برنامه.
     */
    public record ChecklistItem(String key, String title, String status,
                                long total, long okCount, long issueCount,
                                long overdueCount, String detail,
                                String fixRoute, String fixLabel,
                                List<String> samples) {
    }

    /** یک سند پیوست در فهرست بسته؛ برای دانلود تکی و انتخاب zip. */
    public record AttachmentRow(Long id, Long equipmentId,
                                String equipmentCode, String equipmentName,
                                String ownerLabel, String docType,
                                String docTypeLabel, String originalName,
                                String description, long sizeBytes,
                                LocalDate expiryDate, boolean expired,
                                LocalDateTime uploadedAt,
                                String uploadedByName) {
    }

    /** جدول آماده خروجی اکسل/PDF: عنوان، سرستون‌ها و ردیف‌های متنی. */
    public record SheetData(String title, List<String> headers,
                            List<List<String>> rows) {
    }

    /**
     * بسته اسناد اعتباربخشی تولیدشده در لحظه از داده واقعی برنامه
     * (گام ۱۷): بازه شمسی، فیلتر بخش/دسته، شاخص‌ها، چک‌لیست آمادگی،
     * فهرست اسناد پیوست و جدول‌های کامل برای اکسل/PDF. جدول‌ها در
     * پاسخ JSON صفحه نمی‌آیند (فقط در خروجی‌ها) تا پاسخ سبک بماند.
     */
    public record Pack(
            LocalDateTime generatedAt,
            String generatedJalali,
            LocalDate from,
            LocalDate to,
            String fromJalali,
            String toJalali,
            String locationName,
            String categoryName,
            Settings settings,
            double readinessPct,
            List<Indicator> indicators,
            List<ChecklistItem> checklist,
            List<AttachmentRow> attachments,
            List<String> notes,
            @JsonIgnore List<SheetData> sheets) {
    }

    /** درخواست دانلود یکجای اسناد انتخاب‌شده به صورت zip. */
    public record ZipRequest(List<Long> attachmentIds) {
    }
}
