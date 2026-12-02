package ir.negahdar.salamat.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "loaner_assignments")
public class LoanerAssignment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "broken_equipment_id", nullable = false)
    private Equipment brokenEquipment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loaner_equipment_id", nullable = false)
    private Equipment loanerEquipment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_order_id")
    private WorkOrder workOrder;

    @Column(name = "assigned_at", nullable = false)
    private LocalDateTime assignedAt = LocalDateTime.now();

    @Column(name = "returned_at")
    private LocalDateTime returnedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Equipment getBrokenEquipment() { return brokenEquipment; }
    public void setBrokenEquipment(Equipment brokenEquipment) { this.brokenEquipment = brokenEquipment; }
    public Equipment getLoanerEquipment() { return loanerEquipment; }
    public void setLoanerEquipment(Equipment loanerEquipment) { this.loanerEquipment = loanerEquipment; }
    public WorkOrder getWorkOrder() { return workOrder; }
    public void setWorkOrder(WorkOrder workOrder) { this.workOrder = workOrder; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime assignedAt) { this.assignedAt = assignedAt; }
    public LocalDateTime getReturnedAt() { return returnedAt; }
    public void setReturnedAt(LocalDateTime returnedAt) { this.returnedAt = returnedAt; }
}
