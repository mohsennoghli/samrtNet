package ir.negahdar.salamat.modules.planned.model;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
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
import java.time.LocalDateTime;

/**
 * ارزیابی کلاس خطر و AEM یک دستگاه (گام ۸). هر ویرایش سرپرست یک سطر
 * تازه می‌سازد و سابقه ارزیابی‌ها در پرونده دستگاه می‌ماند؛ ارزیابی
 * جاری، تازه‌ترین سطر هر دستگاه است.
 *
 * امتیاز AEM جمع چهار عامل (کارکرد، خطر فیزیکی، نیاز نگهداری، سابقه
 * خرابی) است و در ستون risk_score نگه داشته می‌شود؛ محاسبه و پیشنهاد
 * فاصله PM در AemScoring شفاف و یک‌جا تعریف شده است. سطرهای قدیمی
 * (پیش از گام ۸) عامل‌ها و کلاس دستگاه را ندارند و خالی می‌مانند.
 */
@Entity
@Table(name = "risk_assessments")
public class RiskAssessment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    /** امتیاز AEM (۰ تا ۱۰۰)؛ جمع چهار عامل زیر */
    @Column(name = "risk_score")
    private Integer riskScore;

    /** سطح خطر از روی امتیاز AEM: بالا/متوسط/کم */
    @Enumerated(EnumType.STRING)
    @Column(name = "risk_class", nullable = false, length = 20)
    private RiskClass riskClass;

    @Enumerated(EnumType.STRING)
    @Column(name = "aem_decision", nullable = false, length = 20)
    private AemDecision aemDecision;

    /** کلاس خطر خود دستگاه: I / IIa / IIb / III */
    @Enumerated(EnumType.STRING)
    @Column(name = "device_risk_class", length = 10)
    private DeviceRiskClass deviceRiskClass;

    /** عامل کارکرد دستگاه، ۰ تا ۳۰ */
    @Column(name = "function_score")
    private Integer functionScore;

    /** عامل خطر فیزیکی، ۰ تا ۲۵ */
    @Column(name = "physical_risk_score")
    private Integer physicalRiskScore;

    /** عامل نیاز نگهداری، ۰ تا ۲۵ */
    @Column(name = "maintenance_need_score")
    private Integer maintenanceNeedScore;

    /** عامل سابقه خرابی، ۰ تا ۲۰ */
    @Column(name = "failure_history_score")
    private Integer failureHistoryScore;

    /** فاصله PM پیشنهادی خودکار بر حسب روز، هنگام همین ارزیابی */
    @Column(name = "suggested_pm_interval_days")
    private Integer suggestedPmIntervalDays;

    /** توضیح سرپرست برای این ارزیابی */
    @Column(name = "note", length = 1000)
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessed_by")
    private User assessedBy;

    @Column(name = "assessed_at", nullable = false)
    private LocalDateTime assessedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Equipment getEquipment() { return equipment; }
    public void setEquipment(Equipment equipment) { this.equipment = equipment; }
    public Integer getRiskScore() { return riskScore; }
    public void setRiskScore(Integer riskScore) { this.riskScore = riskScore; }
    public RiskClass getRiskClass() { return riskClass; }
    public void setRiskClass(RiskClass riskClass) { this.riskClass = riskClass; }
    public AemDecision getAemDecision() { return aemDecision; }
    public void setAemDecision(AemDecision aemDecision) { this.aemDecision = aemDecision; }
    public DeviceRiskClass getDeviceRiskClass() { return deviceRiskClass; }
    public void setDeviceRiskClass(DeviceRiskClass deviceRiskClass) { this.deviceRiskClass = deviceRiskClass; }
    public Integer getFunctionScore() { return functionScore; }
    public void setFunctionScore(Integer functionScore) { this.functionScore = functionScore; }
    public Integer getPhysicalRiskScore() { return physicalRiskScore; }
    public void setPhysicalRiskScore(Integer physicalRiskScore) { this.physicalRiskScore = physicalRiskScore; }
    public Integer getMaintenanceNeedScore() { return maintenanceNeedScore; }
    public void setMaintenanceNeedScore(Integer maintenanceNeedScore) { this.maintenanceNeedScore = maintenanceNeedScore; }
    public Integer getFailureHistoryScore() { return failureHistoryScore; }
    public void setFailureHistoryScore(Integer failureHistoryScore) { this.failureHistoryScore = failureHistoryScore; }
    public Integer getSuggestedPmIntervalDays() { return suggestedPmIntervalDays; }
    public void setSuggestedPmIntervalDays(Integer suggestedPmIntervalDays) { this.suggestedPmIntervalDays = suggestedPmIntervalDays; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public User getAssessedBy() { return assessedBy; }
    public void setAssessedBy(User assessedBy) { this.assessedBy = assessedBy; }
    public LocalDateTime getAssessedAt() { return assessedAt; }
    public void setAssessedAt(LocalDateTime assessedAt) { this.assessedAt = assessedAt; }
}
