package ir.negahdar.salamat.modules.contract.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** DTOهای قرارداد سرویس و گارانتی (گام ۱۰). مبلغ‌ها به تومان‌اند. */
public final class ContractDtos {

    private ContractDtos() {
    }

    /** یک دستگاه تحت پوشش قرارداد، با سهم هزینه اختیاری آن. */
    public record EquipmentInput(
            @NotNull(message = "دستگاه تحت پوشش الزامی است") Long equipmentId,
            BigDecimal allocatedAmount
    ) {
    }

    /**
     * ثبت/ویرایش/تمدید قرارداد سرویس. در تمدید، فهرست دستگاه‌ها اگر
     * خالی بماند همان دستگاه‌های قرارداد قبلی گرفته می‌شود.
     */
    public record Save(
            @NotBlank(message = "شماره قرارداد الزامی است")
            @Size(max = 50, message = "شماره قرارداد حداکثر ۵۰ کاراکتر باشد")
            String contractNo,
            @Size(max = 300, message = "عنوان قرارداد حداکثر ۳۰۰ کاراکتر باشد")
            String title,
            @NotBlank(message = "شرکت طرف قرارداد الزامی است")
            @Size(max = 300, message = "نام شرکت حداکثر ۳۰۰ کاراکتر باشد")
            String vendorName,
            @Size(max = 200, message = "نام تماس شرکت حداکثر ۲۰۰ کاراکتر باشد")
            String vendorContactName,
            @Size(max = 50, message = "تلفن شرکت حداکثر ۵۰ کاراکتر باشد")
            String vendorPhone,
            @Size(max = 200, message = "ایمیل شرکت حداکثر ۲۰۰ کاراکتر باشد")
            String vendorEmail,
            @NotNull(message = "تاریخ شروع قرارداد الزامی است") LocalDate startDate,
            @NotNull(message = "تاریخ پایان قرارداد الزامی است") LocalDate endDate,
            @NotNull(message = "مبلغ کل قرارداد الزامی است") BigDecimal amount,
            String serviceLevel,
            Integer responseTimeHours,
            Boolean coversParts,
            Boolean coversLabor,
            Boolean coversLoaner,
            Boolean coversPm,
            Integer installmentCount,
            String notes,
            List<EquipmentInput> equipment
    ) {
    }

    public record Terminate(
            @NotBlank(message = "دلیل فسخ قرارداد الزامی است") String reason
    ) {
    }

    /** ثبت پرداخت یک قسط یا برگرداندن آن به پرداخت‌نشده. */
    public record InstallmentUpdate(
            @NotNull(message = "وضعیت پرداخت قسط الزامی است") Boolean paid,
            LocalDate paidDate,
            String note
    ) {
    }

    /** ثبت/ویرایش گارانتی یک دستگاه: شروع/پایان، شرکت و شرایط. */
    public record WarrantyUpdate(
            LocalDate warrantyStart,
            LocalDate warrantyEnd,
            @Size(max = 300, message = "شرکت گارانتی‌کننده حداکثر ۳۰۰ کاراکتر باشد")
            String warrantyProvider,
            String warrantyTerms
    ) {
    }

    /** قرارداد در فهرست، با وضعیت انقضا، اقساط و هزینه سالانه. */
    public record Summary(
            Long id, String contractNo, String title, String vendorName,
            String vendorContactName, String vendorPhone, String vendorEmail,
            LocalDate startDate, LocalDate endDate, BigDecimal amount,
            BigDecimal annualCost, String serviceLevel, String serviceLevelLabel,
            Integer responseTimeHours, boolean coversParts, boolean coversLabor,
            boolean coversLoaner, boolean coversPm, int installmentCount,
            int paidInstallments, int unpaidInstallments,
            int overdueInstallments, BigDecimal paidAmount,
            BigDecimal unpaidAmount, String status, String statusLabel,
            String expiryState, String expiryStateLabel, long daysLeft,
            int equipmentCount, List<String> equipmentCodes,
            Long previousContractId, String previousContractNo,
            Long nextContractId, String nextContractNo, String notes,
            String createdByName, LocalDateTime createdAt,
            String terminatedByName, LocalDateTime terminatedAt,
            String terminationReason
    ) {
    }

    /** یک دستگاه تحت پوشش با سهم هزینه و هزینه سالانه سهم آن. */
    public record EquipmentItem(
            Long equipmentId, String equipmentCode, String equipmentName,
            String model, String serialNo, String locationName,
            String responsibleUserName, LocalDate coverFrom, LocalDate coverTo,
            BigDecimal allocatedAmount, BigDecimal shareAmount,
            BigDecimal annualShare
    ) {
    }

    public record InstallmentItem(
            Long id, int installmentNo, LocalDate dueDate, BigDecimal amount,
            boolean paid, LocalDate paidDate, boolean overdue, String note
    ) {
    }

    public record HistoryItem(
            Long id, String action, String actionLabel,
            Long relatedContractId, String relatedContractNo,
            String changedByName, LocalDateTime changedAt, String note
    ) {
    }

    public record NoticeLog(
            Long id, String triggerKey, String recipientName,
            String destination, String channel, String status,
            String errorMessage, LocalDateTime createdAt
    ) {
    }

    /** جزئیات قرارداد: خلاصه + دستگاه‌ها + اقساط + سابقه + لاگ هشدار. */
    public record Detail(
            Summary contract, List<EquipmentItem> equipment,
            List<InstallmentItem> installments, List<HistoryItem> history,
            List<NoticeLog> noticeLogs, boolean canManage
    ) {
    }

    /** خلاصه اطلاع‌رسانی هشدار انقضا (داخل برنامه و ایمیل/پیامک). */
    public record NoticeSummary(
            int inAppCount, int emailSmsLogCount,
            Map<String, Long> logStatusCounts, String summary
    ) {
    }

    public record NotifyResult(Detail detail, NoticeSummary notice) {
    }

    /** گارانتی یک دستگاه با وضعیت انقضا. */
    public record WarrantyItem(
            Long equipmentId, String equipmentCode, String equipmentName,
            String model, String locationName, String responsibleUserName,
            LocalDate warrantyStart, LocalDate warrantyEnd, String provider,
            String terms, Long daysLeft, String state, String stateLabel
    ) {
    }

    /** یک قرارداد در پرونده دستگاه، با سهم هزینه همان دستگاه. */
    public record EquipmentContractItem(
            Long contractId, String contractNo, String title, String vendorName,
            LocalDate startDate, LocalDate endDate, BigDecimal amount,
            BigDecimal shareAmount, BigDecimal annualShare,
            String serviceLevelLabel, Integer responseTimeHours,
            boolean coversParts, boolean coversLabor, boolean coversLoaner,
            boolean coversPm, String status, String statusLabel,
            String expiryState, String expiryStateLabel, long daysLeft,
            String previousContractNo
    ) {
    }

    /**
     * قراردادها و گارانتی یک دستگاه برای پنل پرونده آن: پوشش جاری
     * (قرارداد یا گارانتی)، هزینه سالانه جاری و کل هزینه قراردادهای آن.
     */
    public record EquipmentContracts(
            Long equipmentId, String equipmentCode, String equipmentName,
            String coverageType, String coverageState,
            String coverageStateLabel, LocalDate coverageEnd, Long daysLeft,
            String coverageVendor, BigDecimal currentAnnualCost,
            BigDecimal totalContractCost, WarrantyItem warranty,
            List<EquipmentContractItem> contracts,
            List<NoticeLog> warrantyNoticeLogs, boolean canManage
    ) {
    }

    public record WarrantyNotifyResult(
            EquipmentContracts equipment, NoticeSummary notice) {
    }

    /** هزینه قراردادها در یک سال تقویمی (سهم همان سال از هر قرارداد). */
    public record YearCost(int year, BigDecimal amount, int contractCount) {
    }

    /**
     * گزارش قرارداد و گارانتی: رو به انقضا و معوق، هزینه سالانه جاری و
     * به تفکیک سال و شرکت، اقساط پرداخت‌نشده و گارانتی‌های رو به پایان.
     */
    public record Report(
            long totalContracts, long activeContracts, long terminatedContracts,
            long renewedContracts, long expiringIn90, long expiringIn30,
            long expiringIn7, long expiredContracts, long upcomingContracts,
            BigDecimal totalActiveAmount, BigDecimal annualCostActive,
            long unpaidInstallments, long overdueInstallments,
            BigDecimal unpaidAmount, long warrantiesTotal,
            long warrantiesActive, long warrantiesExpiringIn90,
            long warrantiesExpired, Map<String, BigDecimal> annualCostByVendor,
            List<YearCost> annualCosts, List<Summary> expiringList,
            List<Summary> expiredList, List<WarrantyItem> warrantyExpiringList
    ) {
    }

    /** گزینه‌های فرم قرارداد. */
    public record Options(List<EquipmentOption> equipment) {
    }

    public record EquipmentOption(
            Long id, String code, String name, String model,
            String serialNo, String status, String locationName
    ) {
    }
}
