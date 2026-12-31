package ir.negahdar.salamat.modules.prediction.model;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.identity.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * هشدار پیش‌بینی خرابی (گام ۱۹): هشدار هم‌مدل‌ها وقتی دستگاهی خراب
 * می‌شود یا الگوی خرابی گروه بالا می‌رود، و هشدار دستگاه پرخطر.
 * هر هشدار برای یک دستگاه هدف است؛ اعلان داخل برنامه و ایمیل/پیامک
 * از مسیر یادآوری موجود می‌رود و لاگش در notification_logs است.
 */
@Entity
@Table(name = "prediction_alerts", indexes = {
        @Index(name = "idx_prediction_alerts_equipment",
                columnList = "equipment_id, created_at"),
        @Index(name = "idx_prediction_alerts_group",
                columnList = "group_key, alert_type, created_at")
})
public class PredictionAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** دستگاه هدف هشدار (هم‌مدل دستگاه خراب یا خود دستگاه پرخطر). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    /** دستگاهی که خرابیش ماشه هشدار شد؛ برای هشدار پرخطر خالی است. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_equipment_id")
    private Equipment sourceEquipment;

    /** SAME_MODEL_FAILURE / GROUP_PATTERN / HIGH_RISK */
    @Column(name = "alert_type", nullable = false, length = 30)
    private String alertType;

    /** کلید گروه هم‌مدل (سازنده|مدل|دسته) برای ضدتکرار. */
    @Column(name = "group_key", length = 500)
    private String groupKey;

    /** LOW / MEDIUM / HIGH / CRITICAL هنگام ساخت هشدار. */
    @Column(nullable = false, length = 20)
    private String level;

    /** امتیاز خطر دستگاه هدف هنگام ساخت هشدار. */
    @Column(nullable = false)
    private int score;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    /** OPEN / ACKNOWLEDGED */
    @Column(nullable = false, length = 20)
    private String status = "OPEN";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "acknowledged_by")
    private User acknowledgedBy;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Equipment getEquipment() { return equipment; }
    public void setEquipment(Equipment equipment) {
        this.equipment = equipment;
    }
    public Equipment getSourceEquipment() { return sourceEquipment; }
    public void setSourceEquipment(Equipment sourceEquipment) {
        this.sourceEquipment = sourceEquipment;
    }
    public String getAlertType() { return alertType; }
    public void setAlertType(String alertType) { this.alertType = alertType; }
    public String getGroupKey() { return groupKey; }
    public void setGroupKey(String groupKey) { this.groupKey = groupKey; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    public User getAcknowledgedBy() { return acknowledgedBy; }
    public void setAcknowledgedBy(User acknowledgedBy) {
        this.acknowledgedBy = acknowledgedBy;
    }
    public LocalDateTime getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(LocalDateTime acknowledgedAt) {
        this.acknowledgedAt = acknowledgedAt;
    }
}
