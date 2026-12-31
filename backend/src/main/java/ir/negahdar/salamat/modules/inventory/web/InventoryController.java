package ir.negahdar.salamat.modules.inventory.web;

import ir.negahdar.salamat.modules.inventory.service.InventoryService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * انبار قطعات کامل (گام ۱۴): قطعه و حداقل موجودی، گردش موجودی
 * (ورود خرید، تعدیل)، سفارش خرید و تحویل، مصرف و برگشت روی دستور
 * کار، هشدار حداقل موجودی و گزارش انبار و هزینه قطعات با اکسل.
 */
@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/options")
    public InventoryDtos.Options options() {
        return inventoryService.options();
    }

    @GetMapping("/parts")
    public List<InventoryDtos.PartSummary> parts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String stock) {
        return inventoryService.parts(q, category, stock);
    }

    @GetMapping("/parts/{partId}")
    public InventoryDtos.PartDetail partDetail(@PathVariable Long partId) {
        return inventoryService.partDetail(partId);
    }

    @PostMapping("/parts")
    public InventoryDtos.PartDetail createPart(
            @Valid @RequestBody InventoryDtos.PartSave dto) {
        return inventoryService.createPart(dto);
    }

    @PutMapping("/parts/{partId}")
    public InventoryDtos.PartDetail updatePart(
            @PathVariable Long partId,
            @Valid @RequestBody InventoryDtos.PartSave dto) {
        return inventoryService.updatePart(partId, dto);
    }

    @PostMapping("/parts/{partId}/purchase")
    public InventoryDtos.PartDetail purchaseIn(
            @PathVariable Long partId,
            @Valid @RequestBody InventoryDtos.PurchaseIn dto) {
        return inventoryService.purchaseIn(partId, dto);
    }

    @PostMapping("/parts/{partId}/adjust")
    public InventoryDtos.PartDetail adjust(
            @PathVariable Long partId,
            @Valid @RequestBody InventoryDtos.Adjust dto) {
        return inventoryService.adjust(partId, dto);
    }

    @PostMapping("/parts/{partId}/alert")
    public InventoryDtos.AlertResult sendLowStockAlert(
            @PathVariable Long partId) {
        return inventoryService.sendLowStockAlert(partId);
    }

    @GetMapping("/orders")
    public List<InventoryDtos.OrderSummary> orders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q) {
        return inventoryService.orders(status, q);
    }

    @PostMapping("/orders")
    public InventoryDtos.OrderSummary createOrder(
            @Valid @RequestBody InventoryDtos.OrderSave dto) {
        return inventoryService.createOrder(dto);
    }

    @PutMapping("/orders/{orderId}")
    public InventoryDtos.OrderSummary updateOrder(
            @PathVariable Long orderId,
            @Valid @RequestBody InventoryDtos.OrderSave dto) {
        return inventoryService.updateOrder(orderId, dto);
    }

    @PostMapping("/orders/{orderId}/status")
    public InventoryDtos.OrderSummary changeOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody InventoryDtos.OrderStatusChange dto) {
        return inventoryService.changeOrderStatus(orderId, dto);
    }

    @PostMapping("/orders/{orderId}/receive")
    public InventoryDtos.OrderSummary receiveOrder(
            @PathVariable Long orderId,
            @Valid @RequestBody InventoryDtos.OrderReceive dto) {
        return inventoryService.receiveOrder(orderId, dto);
    }

    @GetMapping("/work-orders/{workOrderId}/parts")
    public InventoryDtos.WorkOrderParts workOrderParts(
            @PathVariable Long workOrderId) {
        return inventoryService.workOrderParts(workOrderId);
    }

    @PostMapping("/work-orders/{workOrderId}/parts")
    public InventoryDtos.WorkOrderParts consume(
            @PathVariable Long workOrderId,
            @Valid @RequestBody InventoryDtos.Consume dto) {
        return inventoryService.consume(workOrderId, dto);
    }

    @PostMapping("/work-order-parts/{workOrderPartId}/return")
    public InventoryDtos.WorkOrderParts returnPart(
            @PathVariable Long workOrderPartId,
            @Valid @RequestBody InventoryDtos.ReturnPart dto) {
        return inventoryService.returnPart(workOrderPartId, dto);
    }

    @GetMapping("/equipment/{equipmentId}/parts")
    public InventoryDtos.EquipmentParts equipmentParts(
            @PathVariable Long equipmentId) {
        return inventoryService.equipmentParts(equipmentId);
    }

    @GetMapping("/report")
    public InventoryDtos.Report report(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return inventoryService.report(from, to);
    }

    @GetMapping(value = "/report.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> reportExcel(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("inventory-report.xlsx",
                                        StandardCharsets.UTF_8)
                                .build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(inventoryService.reportExcel(from, to));
    }
}
