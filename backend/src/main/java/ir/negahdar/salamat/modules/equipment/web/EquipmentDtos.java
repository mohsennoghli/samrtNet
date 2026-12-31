package ir.negahdar.salamat.modules.equipment.web;

import ir.negahdar.salamat.modules.equipment.model.EquipmentStatus;
import ir.negahdar.salamat.modules.unplanned.web.WorkOrderDtos;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public final class EquipmentDtos {

    private EquipmentDtos() {
    }

    /** الگوی کد دستگاه: حروف و عدد لاتین و خط تیره و زیرخط، بدون فاصله (مثلاً MED-0001) */
    // رشته خالی هم مجاز است تا در ثبت، کد خودکار ساخته شود؛ در ویرایش @NotBlank جلوی خالی را می‌گیرد.
    private static final String CODE_PATTERN = "^$|^[A-Za-z0-9][A-Za-z0-9_-]*$";
    private static final String CODE_MESSAGE =
            "کد دستگاه فقط می‌تواند شامل حروف و عدد لاتین، خط تیره و زیرخط باشد و نباید فاصله داشته باشد";

    /**
     * ثبت دستگاه جدید. کد اختیاری است: اگر خالی بماند کد خودکار یکتا
     * (پیشوند دسته + شماره دنباله) ساخته می‌شود؛ اگر پر شود یکتا بودنش بررسی می‌شود.
     * وضعیت هم اختیاری است و پیش‌فرض آن «فعال» است.
     */
    public record Create(
            @Pattern(regexp = CODE_PATTERN, message = CODE_MESSAGE)
            @Size(max = 50, message = "کد دستگاه حداکثر ۵۰ کاراکتر باشد") String code,
            @NotBlank(message = "نام دستگاه الزامی است")
            @Size(max = 300, message = "نام دستگاه حداکثر ۳۰۰ کاراکتر باشد") String name,
            @NotNull(message = "دسته‌بندی دستگاه الزامی است") Long categoryId,
            Long manufacturerId,
            @Size(max = 200, message = "مدل حداکثر ۲۰۰ کاراکتر باشد") String model,
            @Size(max = 200, message = "شماره سریال حداکثر ۲۰۰ کاراکتر باشد") String serialNo,
            @Size(max = 200, message = "UDI حداکثر ۲۰۰ کاراکتر باشد") String udi,
            Long locationId,
            Long responsibleUserId,
            EquipmentStatus status,
            LocalDate purchaseDate,
            LocalDate warrantyEnd
    ) {
    }

    /**
     * ویرایش دستگاه با فرم کامل: همه فیلدهای فرم فرستاده می‌شوند و فیلد
     * اختیاریِ خالی یعنی پاک شدن مقدار قبلی. نام و دسته‌بندی الزامی‌اند و
     * کد دستگاه هم باید پر باشد (در فرم ویرایش از قبل پر شده است).
     */
    public record Update(
            @NotBlank(message = "کد دستگاه الزامی است")
            @Pattern(regexp = CODE_PATTERN, message = CODE_MESSAGE)
            @Size(max = 50, message = "کد دستگاه حداکثر ۵۰ کاراکتر باشد") String code,
            @NotBlank(message = "نام دستگاه الزامی است")
            @Size(max = 300, message = "نام دستگاه حداکثر ۳۰۰ کاراکتر باشد") String name,
            @NotNull(message = "دسته‌بندی دستگاه الزامی است") Long categoryId,
            Long manufacturerId,
            @Size(max = 200, message = "مدل حداکثر ۲۰۰ کاراکتر باشد") String model,
            @Size(max = 200, message = "شماره سریال حداکثر ۲۰۰ کاراکتر باشد") String serialNo,
            @Size(max = 200, message = "UDI حداکثر ۲۰۰ کاراکتر باشد") String udi,
            Long locationId,
            Long responsibleUserId,
            EquipmentStatus status,
            LocalDate purchaseDate,
            LocalDate warrantyEnd
    ) {
    }

    public record Response(
            Long id, String code, String name,
            Long categoryId, String categoryName,
            Long manufacturerId, String manufacturerName,
            String model, String serialNo, String udi,
            Long locationId, String locationName,
            Long responsibleUserId, String responsibleUserName,
            EquipmentStatus status,
            LocalDate purchaseDate, LocalDate warrantyEnd,
            // خلاصه کلاس خطر و AEM جاری دستگاه (گام ۸) برای کارت و فهرست؛
            // دستگاه بدون ارزیابی هر چهار مقدار را خالی دارد.
            String deviceRiskClass, Integer aemScore, String riskClass,
            Integer suggestedPmIntervalDays,
            // خلاصه فراخوان‌های باز دستگاه (گام ۹) برای هشدار روی کارت؛
            // تا بسته شدن فراخوان می‌ماند و pending یعنی اقدام تمام نشده.
            int openRecallCount, int openRecallPendingCount,
            String openRecallSeverity,
            // گارانتی و پوشش جاری دستگاه (گام ۱۰) برای نشان روی کارت:
            // قرارداد یا گارانتی فعال/رو به انقضا/منقضی یا بدون پوشش.
            LocalDate warrantyStart, String warrantyProvider,
            String coverageType, String coverageState,
            String coverageStateLabel, LocalDate coverageEnd,
            Long coverageDaysLeft, String coverageVendor,
            // دستگاه جایگزین و جابه‌جایی (گام ۱۱) برای نشان روی کارت:
            // loanerState برای خود دستگاه جایگزین (موجود/در استفاده/
            // خارج از سرویس) و برای دستگاه اصلیِ دارای جایگزین،
            // کد و بخش جایگزینش و معوق بودن برگشت آن.
            boolean loaner, String loanerState, String loanerStateLabel,
            String loanerForEquipmentCode, String loanerDepartmentName,
            LocalDate loanerExpectedReturnDate, boolean loanerOverdue,
            String hasLoanerCode, String hasLoanerName,
            boolean hasLoanerOverdue,
            // پیدا نشد و UTL و اسقاط (گام ۱۲) برای نشان روی کارت:
            // پرونده باز جستجو/UTL با مهلت و معوق بودن و درخواست
            // اسقاط در انتظار تأیید.
            Long missingCaseId, String missingState,
            String missingStateLabel, LocalDate searchDeadline,
            boolean searchOverdue, Long daysMissing,
            boolean pendingDisposal
    ) {
    }

    /** گزینه‌های انتخابی فرم ثبت/ویرایش دستگاه، همه در یک پاسخ */
    public record FormOptions(
            List<CategoryOption> categories,
            List<ManufacturerOption> manufacturers,
            List<LocationOption> locations,
            List<UserOption> responsibleUsers
    ) {
    }

    public record CategoryOption(Long id, String code, String name, Long parentId) {
    }

    public record ManufacturerOption(Long id, String name, String country) {
    }

    public record LocationOption(Long id, String name, Long parentId, String type) {
    }

    public record UserOption(Long id, String fullName, String roleName) {
    }

    public record DocumentDto(Long id, String docType, String filePath, LocalDate expiryDate) {
    }

    public record StatusHistoryDto(Long id, EquipmentStatus status, Long changedById,
                                   String changedAt, String note) {
    }

    /** خلاصه دستور کار در پرونده دستگاه، همراه سابقه تأیید/رد تحویل (گام ۶). */
    public record WorkOrderSummaryDto(Long id, String woNo, String type, String status,
                                      String priority, String openedAt, String closedAt,
                                      String assignedToName,
                                      List<WorkOrderDtos.AcceptanceResponse> acceptances) {
    }

    public record CalibrationSummaryDto(Long id, String performedAt, LocalDate nextDueDate,
                                        String result, String measuredValue, String tolerance) {
    }

    public record PmPlanSummaryDto(Long id, String intervalType, Integer intervalValue,
                                   LocalDate nextDueDate, Integer nextDueMeter, boolean active) {
    }

    /** پرونده کامل تجهیز: همه اطلاعات تجهیز در یک پاسخ */
    public record CompleteRecord(
            Response equipment,
            List<DocumentDto> documents,
            List<StatusHistoryDto> statusHistory,
            List<WorkOrderSummaryDto> workOrders,
            List<CalibrationSummaryDto> calibrations,
            List<PmPlanSummaryDto> pmPlans
    ) {
    }
}
