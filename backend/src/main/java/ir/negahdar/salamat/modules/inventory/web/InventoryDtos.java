package ir.negahdar.salamat.modules.inventory.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** DTOهای انبار قطعات (گام ۱۴). */
public final class InventoryDtos {

    private InventoryDtos() {
    }

    public record UserOption(Long id, String fullName, String roleName) {
    }

    public record EquipmentOption(Long id, String code, String name,
                                  String locationName) {
    }

    /** گزینه‌های فرم قطعه و سفارش: کاربران، دستگاه‌ها، دسته‌ها و واحدها. */
    public record Options(List<UserOption> users,
                          List<EquipmentOption> equipment,
                          List<String> categories, List<String> units) {
    }

    public record PartSummary(
            Long id, String code, String name, String category,
            String compatibleManufacturer, String compatibleModel,
            String unit, String storageLocation,
            BigDecimal purchasePrice, BigDecimal averagePrice,
            int minStock, int currentStock, BigDecimal stockValue,
            String stockState, String stockStateLabel,
            String supplierName, Long warehouseResponsibleId,
            String warehouseResponsibleName, String description,
            int equipmentCount, List<String> equipmentCodes,
            int openOrderQty, LocalDateTime lastMovementAt) {
    }

    public record EquipmentLink(Long equipmentId, String code, String name,
                                String locationName, String note) {
    }

    public record Movement(
            Long id, String type, String typeLabel, int qty,
            BigDecimal unitPrice, Integer balanceAfter, String reason,
            Long workOrderId, String workOrderNo, String orderNo,
            String createdByName, LocalDateTime createdAt) {
    }

    public record Consumption(
            Long id, Long workOrderId, String workOrderNo,
            Long equipmentId, String equipmentCode, String equipmentName,
            String locationName, Long partId, String partCode,
            String partName, String unit, int qty, int returnedQty,
            int netQty, BigDecimal unitPrice, BigDecimal netCost,
            String note, String createdByName, LocalDateTime createdAt) {
    }

    public record NoticeLog(Long id, String triggerKey, String recipientName,
                            String destination, String channel,
                            String status, String message,
                            LocalDateTime createdAt) {
    }

    public record PartDetail(PartSummary part,
                             List<EquipmentLink> equipment,
                             List<Movement> movements,
                             List<OrderSummary> orders,
                             List<Consumption> consumptions,
                             List<NoticeLog> noticeLogs) {
    }

    /**
     * ثبت و ویرایش قطعه؛ کد خالی در ثبت یعنی کد خودکار یکتا و
     * initialStock فقط هنگام ثبت موجودی آغازین را با حرکت ورود ثبت
     * می‌کند (در ویرایش موجودی فقط از گردش انبار عوض می‌شود).
     */
    public record PartSave(
            String code,
            @NotBlank(message = "نام قطعه لازم است") String name,
            String category, String compatibleManufacturer,
            String compatibleModel, String unit, String storageLocation,
            @Min(value = 0, message = "قیمت خرید نمی‌تواند منفی باشد")
            BigDecimal purchasePrice,
            @Min(value = 0, message = "حداقل موجودی نمی‌تواند منفی باشد")
            Integer minStock,
            @Min(value = 0, message = "موجودی آغازین نمی‌تواند منفی باشد")
            Integer initialStock,
            String supplierName, Long warehouseResponsibleId,
            String description, List<Long> equipmentIds) {
    }

    /** ورود خرید مستقیم بدون سفارش. */
    public record PurchaseIn(
            @Min(value = 1, message = "تعداد ورود باید دست‌کم ۱ باشد") int qty,
            @Min(value = 0, message = "قیمت خرید نمی‌تواند منفی باشد")
            BigDecimal unitPrice,
            String supplierName, String reason) {
    }

    /** تعدیل موجودی انبارگردانی به موجودی شمارش‌شده، با دلیل الزامی. */
    public record Adjust(
            @NotNull(message = "موجودی شمارش‌شده لازم است")
            @Min(value = 0, message = "موجودی نمی‌تواند منفی باشد")
            Integer targetStock,
            @NotBlank(message = "دلیل تعدیل موجودی لازم است") String reason) {
    }

    public record OrderSummary(
            Long id, String orderNo, Long partId, String partCode,
            String partName, String unit, String supplierName,
            String supplierContact, int orderedQty, int receivedQty,
            int remainingQty, BigDecimal unitPrice,
            BigDecimal totalAmount, LocalDate expectedDate,
            String status, String statusLabel, boolean overdue,
            String note, String createdByName, LocalDateTime createdAt) {
    }

    public record OrderSave(
            @NotNull(message = "قطعه سفارش لازم است") Long partId,
            @NotBlank(message = "نام تأمین‌کننده لازم است")
            String supplierName,
            String supplierContact,
            @Min(value = 1, message = "تعداد سفارش باید دست‌کم ۱ باشد")
            int qty,
            @Min(value = 0, message = "قیمت سفارش نمی‌تواند منفی باشد")
            BigDecimal unitPrice,
            LocalDate expectedDate, String note, String status) {
    }

    public record OrderStatusChange(
            @NotBlank(message = "وضعیت تازه سفارش لازم است") String status,
            String reason) {
    }

    /** تحویل گرفتن سفارش؛ قیمت خالی یعنی همان قیمت سفارش. */
    public record OrderReceive(
            @Min(value = 1, message = "تعداد تحویل باید دست‌کم ۱ باشد")
            int qty,
            @Min(value = 0, message = "قیمت تحویل نمی‌تواند منفی باشد")
            BigDecimal unitPrice,
            String note) {
    }

    /** مصرف قطعه روی دستور کار. */
    public record Consume(
            @NotNull(message = "قطعه مصرفی لازم است") Long partId,
            @Min(value = 1, message = "تعداد مصرف باید دست‌کم ۱ باشد") int qty,
            String note) {
    }

    /** برگشت قطعه مصرف‌نشده به انبار. */
    public record ReturnPart(
            @Min(value = 1, message = "تعداد برگشت باید دست‌کم ۱ باشد")
            int qty,
            String reason) {
    }

    public record WorkOrderParts(Long workOrderId, String workOrderNo,
                                 Long equipmentId, String equipmentCode,
                                 String equipmentName, String status,
                                 List<Consumption> items,
                                 BigDecimal totalCost) {
    }

    public record EquipmentParts(Long equipmentId, String equipmentCode,
                                 String equipmentName,
                                 List<PartSummary> relatedParts,
                                 List<Consumption> consumptions,
                                 BigDecimal totalCost) {
    }

    /** نتیجه ارسال هشدار حداقل موجودی یک قطعه. */
    public record AlertResult(Long partId, String partCode, int inAppCount,
                              List<NoticeLog> logs, String message) {
    }

    public record CategoryValue(String category, int partCount,
                                BigDecimal stockValue) {
    }

    public record PeriodConsumption(Long partId, String partCode,
                                    String partName, String unit,
                                    int consumedQty, int returnedQty,
                                    int netQty, BigDecimal netCost) {
    }

    public record EquipmentCost(Long equipmentId, String equipmentCode,
                                String equipmentName, String locationName,
                                int consumptionCount, int netQty,
                                BigDecimal netCost) {
    }

    public record LocationCost(String locationName, int consumptionCount,
                               int netQty, BigDecimal netCost) {
    }

    /**
     * گزارش انبار و هزینه قطعات یک دوره: ارزش موجودی، مصرف دوره،
     * هزینه هر دستگاه و بخش، پرمصرف‌ها و زیر حداقل‌ها.
     */
    public record Report(
            LocalDate from, LocalDate to, int partCount, int lowCount,
            int outCount, BigDecimal stockValue,
            int openOrderCount, int openOrderQty,
            BigDecimal openOrderAmount,
            int periodConsumedQty, int periodReturnedQty,
            int periodNetQty, BigDecimal periodNetCost,
            BigDecimal periodPurchaseAmount,
            List<CategoryValue> valueByCategory,
            List<PeriodConsumption> consumption,
            List<PeriodConsumption> topConsumed,
            List<EquipmentCost> costByEquipment,
            List<LocationCost> costByLocation,
            List<PartSummary> lowStock,
            List<OrderSummary> openOrders) {
    }
}
