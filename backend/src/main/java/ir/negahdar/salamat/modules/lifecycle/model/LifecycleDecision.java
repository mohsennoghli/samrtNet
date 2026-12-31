package ir.negahdar.salamat.modules.lifecycle.model;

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
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * تصمیم ثبت‌شده مدیر برای یک دستگاه (گام ۱۵): تصمیم انتخاب‌شده،
 * دلیل، تاریخ و تصمیم‌گیرنده. پیشنهاد خودکار همان لحظه هم کنارش
 * نگه داشته می‌شود تا روشن باشد تصمیم انسانی با پیشنهاد یکی بوده یا
 * نه؛ پیشنهاد خودکار هرگز به‌جای مدیر تصمیم ثبت نمی‌کند.
 */
@Entity
@Table(name = "lifecycle_decisions", indexes = {
        @Index(name = "idx_lifecycle_decisions_equipment",
                columnList = "equipment_id, decided_at")
})
public class LifecycleDecision {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private LifecycleDecisionType decision;

    /** پیشنهاد خودکار سامانه در لحظه ثبت تصمیم. */
    @Enumerated(EnumType.STRING)
    @Column(name = "suggested_decision", length = 30)
    private LifecycleDecisionType suggestedDecision;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private User decidedBy;

    @Column(name = "decided_at", nullable = false)
    private LocalDateTime decidedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Equipment getEquipment() { return equipment; }
    public void setEquipment(Equipment equipment) { this.equipment = equipment; }
    public LifecycleDecisionType getDecision() { return decision; }
    public void setDecision(LifecycleDecisionType decision) { this.decision = decision; }
    public LifecycleDecisionType getSuggestedDecision() { return suggestedDecision; }
    public void setSuggestedDecision(LifecycleDecisionType suggestedDecision) { this.suggestedDecision = suggestedDecision; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public User getDecidedBy() { return decidedBy; }
    public void setDecidedBy(User decidedBy) { this.decidedBy = decidedBy; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
}
