package ir.negahdar.salamat.modules.loaner.model;

import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.equipment.model.Location;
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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * تحویل دستگاه جایگزین (Loaner) به بخش هنگام تعمیر دستگاه اصلی
 * (گام ۱۱): بخش تحویل‌گیرنده، تاریخ برگشت مورد انتظار (مبنای هشدار
 * معوق)، تحویل‌دهنده و تحویل‌گیرنده با نام و امضای دستی ثبت می‌شود؛
 * برگشت هم با وضعیت سلامت، نام و امضای تحویل‌گیرنده برگشت بسته
 * می‌شود. تا returnedAt خالی است تحویل باز و دستگاه در استفاده است.
 */
@Entity
@Table(name = "loaner_assignments")
public class LoanerAssignment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** دستگاه اصلی که در تعمیر است و جایگزین جایش را گرفته است. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "broken_equipment_id", nullable = false)
    private Equipment brokenEquipment;

    /** دستگاه جایگزین از استخر (equipment.is_loaner). */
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

    /** بخشی که جایگزین به آن تحویل شد. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_location_id")
    private Location departmentLocation;

    @Column(name = "expected_return_date")
    private LocalDate expectedReturnDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivered_by")
    private User deliveredBy;

    /** کاربر تحویل‌گیرنده بخش، اگر در سامانه کاربر دارد (برای اعلان). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiver_user_id")
    private User receiverUser;

    @Column(name = "receiver_name", length = 200)
    private String receiverName;

    /** امضای دستی تحویل‌گیرنده بخش (تصویر PNG به‌صورت data URL). */
    @Column(name = "receiver_signature", columnDefinition = "TEXT")
    private String receiverSignature;

    @Column(name = "handover_note", columnDefinition = "TEXT")
    private String handoverNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "returned_by")
    private User returnedBy;

    @Column(name = "return_receiver_name", length = 200)
    private String returnReceiverName;

    @Column(name = "return_signature", columnDefinition = "TEXT")
    private String returnSignature;

    @Enumerated(EnumType.STRING)
    @Column(name = "return_condition", length = 30)
    private LoanerReturnCondition returnCondition;

    @Column(name = "return_note", columnDefinition = "TEXT")
    private String returnNote;

    public boolean isOpen() {
        return returnedAt == null;
    }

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
    public Location getDepartmentLocation() { return departmentLocation; }
    public void setDepartmentLocation(Location departmentLocation) { this.departmentLocation = departmentLocation; }
    public LocalDate getExpectedReturnDate() { return expectedReturnDate; }
    public void setExpectedReturnDate(LocalDate expectedReturnDate) { this.expectedReturnDate = expectedReturnDate; }
    public User getDeliveredBy() { return deliveredBy; }
    public void setDeliveredBy(User deliveredBy) { this.deliveredBy = deliveredBy; }
    public User getReceiverUser() { return receiverUser; }
    public void setReceiverUser(User receiverUser) { this.receiverUser = receiverUser; }
    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }
    public String getReceiverSignature() { return receiverSignature; }
    public void setReceiverSignature(String receiverSignature) { this.receiverSignature = receiverSignature; }
    public String getHandoverNote() { return handoverNote; }
    public void setHandoverNote(String handoverNote) { this.handoverNote = handoverNote; }
    public User getReturnedBy() { return returnedBy; }
    public void setReturnedBy(User returnedBy) { this.returnedBy = returnedBy; }
    public String getReturnReceiverName() { return returnReceiverName; }
    public void setReturnReceiverName(String returnReceiverName) { this.returnReceiverName = returnReceiverName; }
    public String getReturnSignature() { return returnSignature; }
    public void setReturnSignature(String returnSignature) { this.returnSignature = returnSignature; }
    public LoanerReturnCondition getReturnCondition() { return returnCondition; }
    public void setReturnCondition(LoanerReturnCondition returnCondition) { this.returnCondition = returnCondition; }
    public String getReturnNote() { return returnNote; }
    public void setReturnNote(String returnNote) { this.returnNote = returnNote; }
}
