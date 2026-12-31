package ir.negahdar.salamat.modules.planned.model;

import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.unplanned.model.WorkOrder;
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
import java.time.LocalDateTime;

/**
 * نتیجه یک مرحله در اجرای چک‌لیست. مشخصات مرحله (عنوان، نوع نتیجه، واحد و
 * محدوده) هنگام شروع اجرا اینجا کپی می‌شود تا ویرایش بعدی قالب، سابقه
 * پرونده دستگاه را عوض نکند. عکس نتیجه در attachments با مالک
 * PM_EXECUTION_STEP است و برای مرحله ناموفق/خارج از محدوده می‌توان
 * دستور کار اصلاحی ساخت که اینجا پیوند می‌خورد.
 */
@Entity
@Table(name = "pm_checklist_step_results")
public class PmChecklistStepResult {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "execution_id", nullable = false)
    private PmChecklistExecution execution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_step_id")
    private PmChecklistTemplateStep templateStep;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "result_type", nullable = false, length = 20)
    private PmStepResultType resultType;

    @Column(length = 50)
    private String unit;

    @Column(name = "min_value", precision = 14, scale = 4)
    private BigDecimal minValue;

    @Column(name = "max_value", precision = 14, scale = 4)
    private BigDecimal maxValue;

    @Column(name = "photo_required", nullable = false)
    private boolean photoRequired = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PmStepOutcome outcome = PmStepOutcome.PENDING;

    @Column(name = "measured_value", precision = 14, scale = 4)
    private BigDecimal measuredValue;

    @Column(name = "text_value", columnDefinition = "TEXT")
    private String textValue;

    @Column(columnDefinition = "TEXT")
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by")
    private User recordedBy;

    @Column(name = "recorded_at")
    private LocalDateTime recordedAt;

    /** دستور کار اصلاحی ساخته‌شده برای همین مرحله ناموفق. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "corrective_work_order_id")
    private WorkOrder correctiveWorkOrder;

    public boolean isWarning() {
        return outcome == PmStepOutcome.FAILED
                || outcome == PmStepOutcome.OUT_OF_RANGE;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public PmChecklistExecution getExecution() { return execution; }
    public void setExecution(PmChecklistExecution execution) { this.execution = execution; }
    public PmChecklistTemplateStep getTemplateStep() { return templateStep; }
    public void setTemplateStep(PmChecklistTemplateStep templateStep) { this.templateStep = templateStep; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public PmStepResultType getResultType() { return resultType; }
    public void setResultType(PmStepResultType resultType) { this.resultType = resultType; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public BigDecimal getMinValue() { return minValue; }
    public void setMinValue(BigDecimal minValue) { this.minValue = minValue; }
    public BigDecimal getMaxValue() { return maxValue; }
    public void setMaxValue(BigDecimal maxValue) { this.maxValue = maxValue; }
    public boolean isPhotoRequired() { return photoRequired; }
    public void setPhotoRequired(boolean photoRequired) { this.photoRequired = photoRequired; }
    public PmStepOutcome getOutcome() { return outcome; }
    public void setOutcome(PmStepOutcome outcome) { this.outcome = outcome; }
    public BigDecimal getMeasuredValue() { return measuredValue; }
    public void setMeasuredValue(BigDecimal measuredValue) { this.measuredValue = measuredValue; }
    public String getTextValue() { return textValue; }
    public void setTextValue(String textValue) { this.textValue = textValue; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public User getRecordedBy() { return recordedBy; }
    public void setRecordedBy(User recordedBy) { this.recordedBy = recordedBy; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
    public WorkOrder getCorrectiveWorkOrder() { return correctiveWorkOrder; }
    public void setCorrectiveWorkOrder(WorkOrder correctiveWorkOrder) { this.correctiveWorkOrder = correctiveWorkOrder; }
}
