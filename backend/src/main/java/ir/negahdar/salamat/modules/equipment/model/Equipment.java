package ir.negahdar.salamat.modules.equipment.model;

import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.planned.model.Calibration;
import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "equipment", indexes = {
        @Index(name = "idx_equipment_code", columnList = "code"),
        @Index(name = "idx_equipment_serial_no", columnList = "serial_no")
})
public class Equipment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 300)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private EquipmentCategory category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manufacturer_id")
    private Manufacturer manufacturer;

    @Column(length = 200)
    private String model;

    @Column(name = "serial_no", unique = true, length = 200)
    private String serialNo;

    @Column(length = 200)
    private String udi;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id")
    private Location location;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsible_user_id")
    private User responsibleUser;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EquipmentStatus status = EquipmentStatus.ACTIVE;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    /** قیمت خرید دستگاه، تومان (گام ۱۵). */
    @Column(name = "purchase_price", precision = 18, scale = 2)
    private BigDecimal purchasePrice;

    /** عمر مفید مورد انتظار دستگاه به سال (گام ۱۵). */
    @Column(name = "expected_life_years")
    private Integer expectedLifeYears;

    /** قیمت جایگزینی تخمینی (خرید دستگاه تازه هم‌رده)، تومان (گام ۱۵). */
    @Column(name = "replacement_cost_estimate", precision = 18, scale = 2)
    private BigDecimal replacementCostEstimate;

    @Column(name = "warranty_start")
    private LocalDate warrantyStart;

    @Column(name = "warranty_end")
    private LocalDate warrantyEnd;

    /** شرکت گارانتی‌کننده (گام ۱۰). */
    @Column(name = "warranty_provider", length = 300)
    private String warrantyProvider;

    /** شرایط گارانتی (گام ۱۰). */
    @Column(name = "warranty_terms", columnDefinition = "TEXT")
    private String warrantyTerms;

    /** دستگاه استخر جایگزین (Loaner) است (گام ۱۱). */
    @Column(name = "is_loaner", nullable = false)
    private boolean loaner;

    /** محل استقرار اصلی دستگاه جایگزین (واحد مهندسی پزشکی)؛ برگشت به همان‌جا می‌رود. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loaner_home_location_id")
    private Location loanerHomeLocation;

    @OneToMany(mappedBy = "equipment", fetch = FetchType.LAZY)
    private List<EquipmentDocument> documents = new ArrayList<>();

    @OneToMany(mappedBy = "equipment", fetch = FetchType.LAZY)
    private List<EquipmentStatusHistory> statusHistory = new ArrayList<>();

    @OneToMany(mappedBy = "equipment", fetch = FetchType.LAZY)
    private List<WorkOrder> workOrders = new ArrayList<>();

    @OneToMany(mappedBy = "equipment", fetch = FetchType.LAZY)
    private List<Calibration> calibrations = new ArrayList<>();

    @OneToMany(mappedBy = "equipment", fetch = FetchType.LAZY)
    private List<PmPlan> pmPlans = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public EquipmentCategory getCategory() { return category; }
    public void setCategory(EquipmentCategory category) { this.category = category; }
    public Manufacturer getManufacturer() { return manufacturer; }
    public void setManufacturer(Manufacturer manufacturer) { this.manufacturer = manufacturer; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }
    public String getUdi() { return udi; }
    public void setUdi(String udi) { this.udi = udi; }
    public Location getLocation() { return location; }
    public void setLocation(Location location) { this.location = location; }
    public User getResponsibleUser() { return responsibleUser; }
    public void setResponsibleUser(User responsibleUser) { this.responsibleUser = responsibleUser; }
    public EquipmentStatus getStatus() { return status; }
    public void setStatus(EquipmentStatus status) { this.status = status; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }
    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal purchasePrice) { this.purchasePrice = purchasePrice; }
    public Integer getExpectedLifeYears() { return expectedLifeYears; }
    public void setExpectedLifeYears(Integer expectedLifeYears) { this.expectedLifeYears = expectedLifeYears; }
    public BigDecimal getReplacementCostEstimate() { return replacementCostEstimate; }
    public void setReplacementCostEstimate(BigDecimal replacementCostEstimate) { this.replacementCostEstimate = replacementCostEstimate; }
    public LocalDate getWarrantyStart() { return warrantyStart; }
    public void setWarrantyStart(LocalDate warrantyStart) { this.warrantyStart = warrantyStart; }
    public LocalDate getWarrantyEnd() { return warrantyEnd; }
    public void setWarrantyEnd(LocalDate warrantyEnd) { this.warrantyEnd = warrantyEnd; }
    public String getWarrantyProvider() { return warrantyProvider; }
    public void setWarrantyProvider(String warrantyProvider) { this.warrantyProvider = warrantyProvider; }
    public String getWarrantyTerms() { return warrantyTerms; }
    public void setWarrantyTerms(String warrantyTerms) { this.warrantyTerms = warrantyTerms; }
    public boolean isLoaner() { return loaner; }
    public void setLoaner(boolean loaner) { this.loaner = loaner; }
    public Location getLoanerHomeLocation() { return loanerHomeLocation; }
    public void setLoanerHomeLocation(Location loanerHomeLocation) { this.loanerHomeLocation = loanerHomeLocation; }
    public List<EquipmentDocument> getDocuments() { return documents; }
    public List<EquipmentStatusHistory> getStatusHistory() { return statusHistory; }
    public List<WorkOrder> getWorkOrders() { return workOrders; }
    public List<Calibration> getCalibrations() { return calibrations; }
    public List<PmPlan> getPmPlans() { return pmPlans; }
}
