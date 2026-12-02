package ir.negahdar.salamat.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "recall_equipment")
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
    @Column(name = "action_status", nullable = false, length = 20)
    private RecallActionStatus actionStatus = RecallActionStatus.PENDING;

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
    public WorkOrder getWorkOrder() { return workOrder; }
    public void setWorkOrder(WorkOrder workOrder) { this.workOrder = workOrder; }
}
