package ir.negahdar.salamat.modules.unplanned.model;

import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.inventory.model.Part;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * مصرف قطعه روی دستور کار (گام ۱۴): با ثبت مصرف موجودی انبار کم و
 * هزینه قطعه با قیمت واحد همان لحظه (میانگین قیمت) روی دستور کار و
 * دستگاهش ثبت می‌شود. برگشت قطعه مصرف‌نشده returnedQty را زیاد و
 * موجودی را برمی‌گرداند؛ هزینه خالص از (qty − returnedQty) حساب
 * می‌شود تا برگشتی هزینه نداشته باشد.
 */
@Entity
@Table(name = "work_order_parts")
public class WorkOrderPart {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_order_id", nullable = false)
    private WorkOrder workOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "part_id", nullable = false)
    private Part part;

    /** تعداد گرفته‌شده از انبار برای این دستور کار. */
    @Column(nullable = false)
    private int qty;

    /** از این تعداد، چقدر مصرف‌نشده به انبار برگشته است. */
    @Column(name = "returned_qty", nullable = false)
    private int returnedQty = 0;

    /** قیمت واحد هنگام مصرف (میانگین قیمت انبار)، تومان. */
    @Column(name = "unit_price", precision = 18, scale = 2)
    private BigDecimal unitPrice;

    @Column(length = 500)
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public WorkOrder getWorkOrder() { return workOrder; }
    public void setWorkOrder(WorkOrder workOrder) { this.workOrder = workOrder; }
    public Part getPart() { return part; }
    public void setPart(Part part) { this.part = part; }
    public int getQty() { return qty; }
    public void setQty(int qty) { this.qty = qty; }
    public int getReturnedQty() { return returnedQty; }
    public void setReturnedQty(int returnedQty) { this.returnedQty = returnedQty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    /** تعداد واقعاً مصرف‌شده (پس از برگشت). */
    public int netQty() {
        return Math.max(0, qty - returnedQty);
    }

    /** هزینه خالص قطعه روی دستور کار (تومان). */
    public BigDecimal netCost() {
        BigDecimal price = unitPrice == null ? BigDecimal.ZERO : unitPrice;
        return price.multiply(BigDecimal.valueOf(netQty()));
    }
}
