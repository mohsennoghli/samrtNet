package ir.negahdar.salamat.modules.contract.model;

import ir.negahdar.salamat.modules.identity.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * قرارداد سرویس یک دستگاه یا گروهی از دستگاه‌ها با شرکت طرف قرارداد
 * (گام ۱۰): شماره قرارداد، شرکت و تماس آن، شروع/پایان، مبلغ کل و
 * اقساط، سطح خدمت و زمان پاسخ، پوشش قطعه/اجرت/دستگاه جایگزین/PM.
 * تمدید، قرارداد تازه‌ای با previousContract می‌سازد و این قرارداد
 * «تمدیدشده» می‌شود تا سابقه زنجیره بماند.
 */
@Entity
@Table(name = "service_contracts")
public class ServiceContract {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_no", nullable = false, unique = true, length = 50)
    private String contractNo;

    @Column(length = 300)
    private String title;

    @Column(name = "vendor_name", nullable = false, length = 300)
    private String vendorName;

    @Column(name = "vendor_contact_name", length = 200)
    private String vendorContactName;

    @Column(name = "vendor_phone", length = 50)
    private String vendorPhone;

    @Column(name = "vendor_email", length = 200)
    private String vendorEmail;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    /** مبلغ کل قرارداد به تومان. */
    @Column(precision = 18, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_level", nullable = false, length = 20)
    private ServiceLevel serviceLevel = ServiceLevel.STANDARD;

    /** زمان پاسخ شرکت به ساعت (SLA). */
    @Column(name = "response_time_hours")
    private Integer responseTimeHours;

    @Column(name = "covers_parts", nullable = false)
    private boolean coversParts;

    @Column(name = "covers_labor", nullable = false)
    private boolean coversLabor = true;

    /** پوشش دستگاه جایگزین هنگام تعمیر. */
    @Column(name = "covers_loaner", nullable = false)
    private boolean coversLoaner;

    @Column(name = "covers_pm", nullable = false)
    private boolean coversPm;

    @Column(name = "installment_count", nullable = false)
    private int installmentCount = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ContractStatus status = ContractStatus.ACTIVE;

    /** قرارداد قبلی که این قرارداد تمدید آن است. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "previous_contract_id")
    private ServiceContract previousContract;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "terminated_by")
    private User terminatedBy;

    @Column(name = "terminated_at")
    private LocalDateTime terminatedAt;

    @Column(name = "termination_reason", columnDefinition = "TEXT")
    private String terminationReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getVendorName() { return vendorName; }
    public void setVendorName(String vendorName) { this.vendorName = vendorName; }
    public String getVendorContactName() { return vendorContactName; }
    public void setVendorContactName(String vendorContactName) { this.vendorContactName = vendorContactName; }
    public String getVendorPhone() { return vendorPhone; }
    public void setVendorPhone(String vendorPhone) { this.vendorPhone = vendorPhone; }
    public String getVendorEmail() { return vendorEmail; }
    public void setVendorEmail(String vendorEmail) { this.vendorEmail = vendorEmail; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public ServiceLevel getServiceLevel() { return serviceLevel; }
    public void setServiceLevel(ServiceLevel serviceLevel) { this.serviceLevel = serviceLevel; }
    public Integer getResponseTimeHours() { return responseTimeHours; }
    public void setResponseTimeHours(Integer responseTimeHours) { this.responseTimeHours = responseTimeHours; }
    public boolean isCoversParts() { return coversParts; }
    public void setCoversParts(boolean coversParts) { this.coversParts = coversParts; }
    public boolean isCoversLabor() { return coversLabor; }
    public void setCoversLabor(boolean coversLabor) { this.coversLabor = coversLabor; }
    public boolean isCoversLoaner() { return coversLoaner; }
    public void setCoversLoaner(boolean coversLoaner) { this.coversLoaner = coversLoaner; }
    public boolean isCoversPm() { return coversPm; }
    public void setCoversPm(boolean coversPm) { this.coversPm = coversPm; }
    public int getInstallmentCount() { return installmentCount; }
    public void setInstallmentCount(int installmentCount) { this.installmentCount = installmentCount; }
    public ContractStatus getStatus() { return status; }
    public void setStatus(ContractStatus status) { this.status = status; }
    public ServiceContract getPreviousContract() { return previousContract; }
    public void setPreviousContract(ServiceContract previousContract) { this.previousContract = previousContract; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public User getTerminatedBy() { return terminatedBy; }
    public void setTerminatedBy(User terminatedBy) { this.terminatedBy = terminatedBy; }
    public LocalDateTime getTerminatedAt() { return terminatedAt; }
    public void setTerminatedAt(LocalDateTime terminatedAt) { this.terminatedAt = terminatedAt; }
    public String getTerminationReason() { return terminationReason; }
    public void setTerminationReason(String terminationReason) { this.terminationReason = terminationReason; }
}
