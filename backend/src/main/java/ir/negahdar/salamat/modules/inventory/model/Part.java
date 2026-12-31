package ir.negahdar.salamat.modules.inventory.model;

import ir.negahdar.salamat.modules.identity.model.User;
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

/**
 * قطعه انبار (گام ۱۴): کد یکتا، نام، دسته، سازنده و مدل سازگار، واحد،
 * محل انبار، قیمت خرید و میانگین قیمت موزون، حداقل موجودی و موجودی
 * فعلی. موجودی فقط از گردش انبار (ورود خرید، مصرف روی دستور کار،
 * برگشت و تعدیل) تغییر می‌کند و منفی نمی‌شود؛ دستگاه‌های مرتبط در
 * جدول part_equipment نگه داشته می‌شوند.
 */
@Entity
@Table(name = "parts")
public class Part {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 300)
    private String name;

    /** دسته قطعه؛ مثلاً «مصرفی تنفسی»، «الکترونیکی»، «مکانیکی». */
    @Column(length = 100)
    private String category;

    /** سازنده دستگاهی که قطعه با آن سازگار است؛ مثلاً Philips. */
    @Column(name = "compatible_manufacturer", length = 200)
    private String compatibleManufacturer;

    /** مدل دستگاه سازگار؛ مثلاً IntelliVue MX750. */
    @Column(name = "compatible_model", length = 200)
    private String compatibleModel;

    @Column(nullable = false, length = 50)
    private String unit = "عدد";

    /** محل نگهداری در انبار؛ مثلاً «انبار مهندسی پزشکی، قفسه ۳». */
    @Column(name = "storage_location", length = 200)
    private String storageLocation;

    /** آخرین قیمت خرید هر واحد (تومان). */
    @Column(name = "purchase_price", precision = 18, scale = 2)
    private BigDecimal purchasePrice;

    /**
     * میانگین قیمت موزون هر واحد (تومان): با هر ورود خرید از روی
     * موجودی و میانگین قبلی به‌روز می‌شود و مبنای هزینه مصرف است.
     */
    @Column(name = "average_price", precision = 18, scale = 2)
    private BigDecimal averagePrice;

    @Column(name = "min_stock", nullable = false)
    private int minStock = 0;

    @Column(name = "current_stock", nullable = false)
    private int currentStock = 0;

    /** تأمین‌کننده پیش‌فرض قطعه. */
    @Column(name = "supplier_name", length = 300)
    private String supplierName;

    /** مسئول انبار این قطعه؛ هشدار حداقل موجودی به او هم می‌رود. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_responsible_id")
    private User warehouseResponsible;

    @Column(columnDefinition = "TEXT")
    private String description;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getCompatibleManufacturer() { return compatibleManufacturer; }
    public void setCompatibleManufacturer(String compatibleManufacturer) {
        this.compatibleManufacturer = compatibleManufacturer;
    }
    public String getCompatibleModel() { return compatibleModel; }
    public void setCompatibleModel(String compatibleModel) {
        this.compatibleModel = compatibleModel;
    }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public String getStorageLocation() { return storageLocation; }
    public void setStorageLocation(String storageLocation) {
        this.storageLocation = storageLocation;
    }
    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal purchasePrice) {
        this.purchasePrice = purchasePrice;
    }
    public BigDecimal getAveragePrice() { return averagePrice; }
    public void setAveragePrice(BigDecimal averagePrice) {
        this.averagePrice = averagePrice;
    }
    public int getMinStock() { return minStock; }
    public void setMinStock(int minStock) { this.minStock = minStock; }
    public int getCurrentStock() { return currentStock; }
    public void setCurrentStock(int currentStock) { this.currentStock = currentStock; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }
    public User getWarehouseResponsible() { return warehouseResponsible; }
    public void setWarehouseResponsible(User warehouseResponsible) {
        this.warehouseResponsible = warehouseResponsible;
    }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    /** زیر حداقل موجودی است (شامل اتمام وقتی حداقل صفر نیست). */
    public boolean isLowStock() {
        return minStock > 0 && currentStock < minStock;
    }

    /** قیمت مبنای هزینه و ارزش موجودی: میانگین، وگرنه آخرین خرید. */
    public BigDecimal effectivePrice() {
        if (averagePrice != null) {
            return averagePrice;
        }
        return purchasePrice == null ? BigDecimal.ZERO : purchasePrice;
    }
}
