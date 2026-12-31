package ir.negahdar.salamat.modules.contract.model;

import ir.negahdar.salamat.modules.equipment.model.Manufacturer;
import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.inventory.model.Part;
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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * فراخوان (Recall) دستگاه یا قطعه (گام ۹): اطلاعیه سازنده/وزارت/داخلی
 * با شماره اطلاعیه، معیار مشمول (سازنده، مدل، سریال یا بازه سریال،
 * قطعه)، شدت خطر، اقدام لازم و مهلت. دستگاه‌های مشمول هنگام ثبت با
 * تطبیق خودکار در recall_equipment می‌نشینند و تا بسته شدن فراخوان
 * هشدار روی کارت و پرونده‌شان می‌ماند.
 */
@Entity
@Table(name = "recalls")
public class Recall {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** شماره اطلاعیه فراخوان (یکتا). */
    @Column(name = "reference_no", nullable = false, unique = true, length = 100)
    private String referenceNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    private RecallSourceType sourceType = RecallSourceType.MANUFACTURER;

    /** نام/توضیح منبع، مثلاً نام شرکت نماینده یا شماره نامه وزارت. */
    @Column(length = 200)
    private String source;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manufacturer_id")
    private Manufacturer manufacturer;

    @Column(length = 200)
    private String model;

    /** سریال‌های مشخص مشمول، جدا شده با کاما یا خط تازه. */
    @Column(name = "serial_nos", columnDefinition = "TEXT")
    private String serialNos;

    @Column(name = "serial_from", length = 200)
    private String serialFrom;

    @Column(name = "serial_to", length = 200)
    private String serialTo;

    /** قطعه مشمول از انبار قطعات (اگر در سیستم ثبت شده باشد). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "part_id")
    private Part part;

    /** نام قطعه مشمول وقتی در انبار ثبت نشده یا برای توضیح بیشتر. */
    @Column(name = "affected_part_name", length = 300)
    private String affectedPartName;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecallSeverity severity = RecallSeverity.MEDIUM;

    /** اقدام لازم طبق اطلاعیه (خروج از سرویس، تعویض قطعه، به‌روزرسانی و...). */
    @Column(name = "required_action", columnDefinition = "TEXT")
    private String requiredAction;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt = LocalDateTime.now();

    /** مهلت انجام اقدام روی همه دستگاه‌های مشمول. */
    @Column(name = "deadline")
    private LocalDate deadline;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecallStatus status = RecallStatus.OPEN;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "closed_by")
    private User closedBy;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "close_note", columnDefinition = "TEXT")
    private String closeNote;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getReferenceNo() { return referenceNo; }
    public void setReferenceNo(String referenceNo) { this.referenceNo = referenceNo; }
    public RecallSourceType getSourceType() { return sourceType; }
    public void setSourceType(RecallSourceType sourceType) { this.sourceType = sourceType; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Manufacturer getManufacturer() { return manufacturer; }
    public void setManufacturer(Manufacturer manufacturer) { this.manufacturer = manufacturer; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getSerialNos() { return serialNos; }
    public void setSerialNos(String serialNos) { this.serialNos = serialNos; }
    public String getSerialFrom() { return serialFrom; }
    public void setSerialFrom(String serialFrom) { this.serialFrom = serialFrom; }
    public String getSerialTo() { return serialTo; }
    public void setSerialTo(String serialTo) { this.serialTo = serialTo; }
    public Part getPart() { return part; }
    public void setPart(Part part) { this.part = part; }
    public String getAffectedPartName() { return affectedPartName; }
    public void setAffectedPartName(String affectedPartName) { this.affectedPartName = affectedPartName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public RecallSeverity getSeverity() { return severity; }
    public void setSeverity(RecallSeverity severity) { this.severity = severity; }
    public String getRequiredAction() { return requiredAction; }
    public void setRequiredAction(String requiredAction) { this.requiredAction = requiredAction; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public void setIssuedAt(LocalDateTime issuedAt) { this.issuedAt = issuedAt; }
    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }
    public RecallStatus getStatus() { return status; }
    public void setStatus(RecallStatus status) { this.status = status; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public User getClosedBy() { return closedBy; }
    public void setClosedBy(User closedBy) { this.closedBy = closedBy; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public String getCloseNote() { return closeNote; }
    public void setCloseNote(String closeNote) { this.closeNote = closeNote; }
}
