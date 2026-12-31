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
import java.time.LocalDateTime;

/** سابقه تغییر وضعیت اقدام روی یک دستگاه مشمول فراخوان (گام ۹). */
@Entity
@Table(name = "recall_equipment_history")
public class RecallEquipmentHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recall_equipment_id", nullable = false)
    private RecallEquipment recallEquipment;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_status", nullable = false, length = 30)
    private RecallActionStatus actionStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by")
    private User changedBy;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt = LocalDateTime.now();

    @Column(columnDefinition = "TEXT")
    private String note;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public RecallEquipment getRecallEquipment() { return recallEquipment; }
    public void setRecallEquipment(RecallEquipment recallEquipment) {
        this.recallEquipment = recallEquipment;
    }
    public RecallActionStatus getActionStatus() { return actionStatus; }
    public void setActionStatus(RecallActionStatus actionStatus) {
        this.actionStatus = actionStatus;
    }
    public User getChangedBy() { return changedBy; }
    public void setChangedBy(User changedBy) { this.changedBy = changedBy; }
    public LocalDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(LocalDateTime changedAt) { this.changedAt = changedAt; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
