package ir.negahdar.salamat.modules.notification.model;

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
 * اعلان داخل برنامه برای یک کاربر (گام ۶): مثلاً «دستور کار انجام شد و
 * در انتظار تأیید بخش است» برای درخواست‌کننده و سرپرست، یا «تحویل رد شد»
 * برای تکنسین. work_order_id برای باز کردن همان دستور کار از روی اعلان است.
 */
@Entity
@Table(name = "user_notifications", indexes = {
        @Index(name = "idx_user_notifications_user", columnList = "user_id, is_read, created_at")
})
public class UserNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(name = "work_order_id")
    private Long workOrderId;

    /** فراخوان مرتبط (گام ۹)؛ کلیک روی اعلان صفحه فراخوان‌ها را باز می‌کند. */
    @Column(name = "recall_id")
    private Long recallId;

    /** قرارداد مرتبط (گام ۱۰)؛ کلیک روی اعلان صفحه قراردادها را باز می‌کند. */
    @Column(name = "service_contract_id")
    private Long serviceContractId;

    /** دستگاه مرتبط هشدار گارانتی (گام ۱۰)؛ کلیک پرونده دستگاه را باز می‌کند. */
    @Column(name = "equipment_id")
    private Long equipmentId;

    /** تحویل جایگزین مرتبط (گام ۱۱)؛ کلیک روی اعلان صفحه جایگزین‌ها را باز می‌کند. */
    @Column(name = "loaner_assignment_id")
    private Long loanerAssignmentId;

    /** پرونده پیدا نشد/UTL مرتبط (گام ۱۲)؛ کلیک صفحه پیدا نشد و UTL را باز می‌کند. */
    @Column(name = "missing_case_id")
    private Long missingCaseId;

    /** اقدام گروهی هم‌مدل‌ها مرتبط هشدار گروهی (گام ۱۳)؛ کلیک صفحه هم‌مدل‌ها را باز می‌کند. */
    @Column(name = "group_action_id")
    private Long groupActionId;

    /** قطعه مرتبط هشدار حداقل موجودی (گام ۱۴)؛ کلیک صفحه انبار قطعات را باز می‌کند. */
    @Column(name = "part_id")
    private Long partId;

    /** کلید ماشه هشدار انقضا برای جلوگیری از اعلان تکراری (گام ۱۰). */
    @Column(name = "trigger_key", length = 80)
    private String triggerKey;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Long getWorkOrderId() { return workOrderId; }
    public void setWorkOrderId(Long workOrderId) { this.workOrderId = workOrderId; }
    public Long getRecallId() { return recallId; }
    public void setRecallId(Long recallId) { this.recallId = recallId; }
    public Long getServiceContractId() { return serviceContractId; }
    public void setServiceContractId(Long serviceContractId) { this.serviceContractId = serviceContractId; }
    public Long getEquipmentId() { return equipmentId; }
    public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
    public Long getLoanerAssignmentId() { return loanerAssignmentId; }
    public void setLoanerAssignmentId(Long loanerAssignmentId) { this.loanerAssignmentId = loanerAssignmentId; }
    public Long getMissingCaseId() { return missingCaseId; }
    public void setMissingCaseId(Long missingCaseId) { this.missingCaseId = missingCaseId; }
    public Long getGroupActionId() { return groupActionId; }
    public void setGroupActionId(Long groupActionId) { this.groupActionId = groupActionId; }
    public Long getPartId() { return partId; }
    public void setPartId(Long partId) { this.partId = partId; }
    public String getTriggerKey() { return triggerKey; }
    public void setTriggerKey(String triggerKey) { this.triggerKey = triggerKey; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
