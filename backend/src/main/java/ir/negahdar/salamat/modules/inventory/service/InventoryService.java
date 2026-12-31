package ir.negahdar.salamat.modules.inventory.service;

import ir.negahdar.salamat.modules.inventory.web.InventoryDtos;
import java.time.LocalDate;
import java.util.List;

/**
 * انبار قطعات کامل (گام ۱۴): قطعه با حداقل موجودی و میانگین قیمت،
 * گردش موجودی با سابقه هر حرکت، سفارش خرید و تحویل، مصرف روی دستور
 * کار و برگشت، هشدار حداقل موجودی و گزارش انبار و هزینه قطعات.
 */
public interface InventoryService {

    InventoryDtos.Options options();

    /** فهرست قطعات با جستجو، دسته و وضعیت موجودی (ALL/LOW/OUT/OK). */
    List<InventoryDtos.PartSummary> parts(String q, String category,
                                          String stock);

    InventoryDtos.PartDetail partDetail(Long partId);

    InventoryDtos.PartDetail createPart(InventoryDtos.PartSave dto);

    InventoryDtos.PartDetail updatePart(Long partId,
                                       InventoryDtos.PartSave dto);

    /** ورود خرید مستقیم؛ موجودی و میانگین قیمت به‌روز می‌شود. */
    InventoryDtos.PartDetail purchaseIn(Long partId,
                                        InventoryDtos.PurchaseIn dto);

    /** تعدیل موجودی انبارگردانی با دلیل الزامی. */
    InventoryDtos.PartDetail adjust(Long partId, InventoryDtos.Adjust dto);

    /** ارسال دستی هشدار حداقل موجودی به سرپرست و مسئول انبار. */
    InventoryDtos.AlertResult sendLowStockAlert(Long partId);

    List<InventoryDtos.OrderSummary> orders(String status, String q);

    InventoryDtos.OrderSummary createOrder(InventoryDtos.OrderSave dto);

    InventoryDtos.OrderSummary updateOrder(Long orderId,
                                           InventoryDtos.OrderSave dto);

    /** تغییر وضعیت سفارش: سفارش‌شده یا لغو (تحویل کامل فقط با تحویل). */
    InventoryDtos.OrderSummary changeOrderStatus(
            Long orderId, InventoryDtos.OrderStatusChange dto);

    /** تحویل گرفتن سفارش؛ موجودی زیاد و وضعیت جزئی/کامل می‌شود. */
    InventoryDtos.OrderSummary receiveOrder(Long orderId,
                                            InventoryDtos.OrderReceive dto);

    InventoryDtos.WorkOrderParts workOrderParts(Long workOrderId);

    /** مصرف قطعه روی دستور کار؛ بیش از موجودی ممکن نیست. */
    InventoryDtos.WorkOrderParts consume(Long workOrderId,
                                         InventoryDtos.Consume dto);

    /** برگشت قطعه مصرف‌نشده از دستور کار به انبار. */
    InventoryDtos.WorkOrderParts returnPart(Long workOrderPartId,
                                            InventoryDtos.ReturnPart dto);

    InventoryDtos.EquipmentParts equipmentParts(Long equipmentId);

    InventoryDtos.Report report(LocalDate from, LocalDate to);

    byte[] reportExcel(LocalDate from, LocalDate to);
}
