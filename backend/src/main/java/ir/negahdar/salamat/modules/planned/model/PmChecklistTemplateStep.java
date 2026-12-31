package ir.negahdar.salamat.modules.planned.model;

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

/**
 * یک مرحله قالب چک‌لیست PM: عنوان، توضیح، نوع نتیجه و برای اندازه‌گیری
 * واحد و محدوده مجاز. عکس راهنمای مرحله در جدول attachments با مالک
 * PM_TEMPLATE_STEP نگه داشته می‌شود.
 */
@Entity
@Table(name = "pm_checklist_template_steps")
public class PmChecklistTemplateStep {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    private PmChecklistTemplate template;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "result_type", nullable = false, length = 20)
    private PmStepResultType resultType = PmStepResultType.PASS_FAIL;

    @Column(length = 50)
    private String unit;

    @Column(name = "min_value", precision = 14, scale = 4)
    private BigDecimal minValue;

    @Column(name = "max_value", precision = 14, scale = 4)
    private BigDecimal maxValue;

    /** عکس نتیجه این مرحله برای تمام‌کردن چک‌لیست الزامی است. */
    @Column(name = "photo_required", nullable = false)
    private boolean photoRequired = false;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public PmChecklistTemplate getTemplate() { return template; }
    public void setTemplate(PmChecklistTemplate template) { this.template = template; }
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
}
