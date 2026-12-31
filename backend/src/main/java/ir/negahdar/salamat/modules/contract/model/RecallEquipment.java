package ir.negahdar.salamat.modules.contract.model;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

/**
 * یک دستگاه مشمول فراخوان (گام ۹) با وضعیت اقدام، مسئول پیگیری،
 * دلیل تطبیق و تاریخ آخرین تغییر؛ سابقه هر تغییر در
 * recall_equipment_history می‌ماند.
 */
@Entity
@Table(name = "recall_equipment", uniqueConstraints = @UniqueConstraint(
        name = "uq_recall_equipment", columnNames = {"recall_id", "equipment_id"}))
public class RecallEquipment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recall_id", nullable = false)
    private Recall recall;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_status", nullable = false, length = 30)
    private RecallActionStatus actionStatus = RecallActionStatus.IDENTIFIED;

    /** مسئول پیگیری اقدام روی همین دستگاه؛ پیش‌فرض مسئول خود دستگاه است. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsible_user_id")
    private User responsibleUser;

    /** چرا این دستگاه مشمول شد (مدل، بازه سریال، قطعه، دستی و...). */
    @Column(name = "match_reason", length = 500)
    private String matchReason;

    @Column(name = "identified_at", nullable = false)
    private LocalDateTime identifiedAt = LocalDateTime.now();

    @Column(name = "status_changed_at", nullable = false)
    private LocalDateTime statusChangedAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "status_changed_by")
    private User statusChangedBy;

    @Column(columnDefinition = "TEXT")
    private String note;

    /** دستور کار اصلاحی مرتبط، اگر ساخته شده باشد. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_order_id")
    private WorkOrder workOrder;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Recall getRecall() { return recall; }
    public void setRecall(Recall recall) { this.recall = recall; }
    public Equipment getEquipment() { return equipment; }
    public void setEquipment(Equipment equipment) { this.equipment = equipment; }
    public RecallActionStatus getActionStatus() { return actionStatus; }
    public void setActionStatus(RecallActionStatus actionStatus) { this.actionStatus = actionStatus; }
    public User getResponsibleUser() { return responsibleUser; }
    public void setResponsibleUser(User responsibleUser) { this.responsibleUser = responsibleUser; }
    public String getMatchReason() { return matchReason; }
    public void setMatchReason(String matchReason) { this.matchReason = matchReason; }
    public LocalDateTime getIdentifiedAt() { return identifiedAt; }
    public void setIdentifiedAt(LocalDateTime identifiedAt) { this.identifiedAt = identifiedAt; }
    public LocalDateTime getStatusChangedAt() { return statusChangedAt; }
    public void setStatusChangedAt(LocalDateTime statusChangedAt) { this.statusChangedAt = statusChangedAt; }
    public User getStatusChangedBy() { return statusChangedBy; }
    public void setStatusChangedBy(User statusChangedBy) { this.statusChangedBy = statusChangedBy; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public WorkOrder getWorkOrder() { return workOrder; }
    public void setWorkOrder(WorkOrder workOrder) { this.workOrder = workOrder; }
}
