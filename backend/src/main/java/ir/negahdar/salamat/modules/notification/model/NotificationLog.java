package ir.negahdar.salamat.modules.notification.model;

import ir.negahdar.salamat.modules.identity.model.User;
import ir.negahdar.salamat.modules.contract.model.Recall;
import ir.negahdar.salamat.modules.contract.model.ServiceContract;
import ir.negahdar.salamat.modules.equipment.model.Equipment;
import ir.negahdar.salamat.modules.loaner.model.LoanerAssignment;
import ir.negahdar.salamat.modules.missing.model.MissingCase;
import ir.negahdar.salamat.modules.inventory.model.Part;
import ir.negahdar.salamat.modules.planned.model.PmPlan;
import ir.negahdar.salamat.modules.samemodel.model.SameModelGroupAction;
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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * لاگ هر یادآوری سررسید. ترکیب (برنامه، تاریخ سررسید، کلید ماشه، گیرنده، کانال)
 * یکتاست تا یک یادآوری دوبار فرستاده نشود؛ کلید ماشه مثل «D7» (۷ روز قبل)،
 * «D0» (روز سررسید)، «OVERDUE-2026-12-30» (عقب‌افتاده در آن روز) یا «TEST».
 * برای ارسال آزمایشی برنامه نت خالی است.
 */
@Entity
@Table(name = "notification_logs",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_notification_log_dedup",
                columnNames = {"pm_plan_id", "due_date", "trigger_key", "recipient_user_id", "channel"}),
        indexes = {
                @Index(name = "idx_notification_logs_created_at", columnList = "created_at"),
                @Index(name = "idx_notification_logs_pm_plan", columnList = "pm_plan_id")
        })
public class NotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pm_plan_id")
    private PmPlan pmPlan;

    /** فراخوان مرتبط (گام ۹)؛ برای اطلاع‌رسانی فراخوان و یادآوری مهلتش. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recall_id")
    private Recall recall;

    /** قرارداد مرتبط هشدار انقضا (گام ۱۰). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_contract_id")
    private ServiceContract serviceContract;

    /** دستگاه مرتبط هشدار انقضای گارانتی (گام ۱۰). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id")
    private Equipment equipment;

    /** تحویل جایگزین مرتبط هشدار برگشت‌نشده و معوق (گام ۱۱). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loaner_assignment_id")
    private LoanerAssignment loanerAssignment;

    /** پرونده پیدا نشد/UTL مرتبط هشدار مهلت جستجو و UTL (گام ۱۲). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "missing_case_id")
    private MissingCase missingCase;

    /** اقدام گروهی هم‌مدل‌ها مرتبط هشدار گروهی (گام ۱۳). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_action_id")
    private SameModelGroupAction groupAction;

    /** قطعه مرتبط هشدار حداقل موجودی انبار (گام ۱۴). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "part_id")
    private Part part;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "trigger_key", nullable = false, length = 50)
    private String triggerKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_user_id")
    private User recipientUser;

    @Column(name = "recipient_name", length = 200)
    private String recipientName;

    /** شماره موبایل یا ایمیلی که پیام برای آن ساخته شد. */
    @Column(length = 200)
    private String destination;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private NotificationChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationStatus status;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public PmPlan getPmPlan() { return pmPlan; }
    public void setPmPlan(PmPlan pmPlan) { this.pmPlan = pmPlan; }
    public Recall getRecall() { return recall; }
    public void setRecall(Recall recall) { this.recall = recall; }
    public ServiceContract getServiceContract() { return serviceContract; }
    public void setServiceContract(ServiceContract serviceContract) { this.serviceContract = serviceContract; }
    public Equipment getEquipment() { return equipment; }
    public void setEquipment(Equipment equipment) { this.equipment = equipment; }
    public LoanerAssignment getLoanerAssignment() { return loanerAssignment; }
    public void setLoanerAssignment(LoanerAssignment loanerAssignment) { this.loanerAssignment = loanerAssignment; }
    public MissingCase getMissingCase() { return missingCase; }
    public void setMissingCase(MissingCase missingCase) { this.missingCase = missingCase; }
    public SameModelGroupAction getGroupAction() { return groupAction; }
    public void setGroupAction(SameModelGroupAction groupAction) { this.groupAction = groupAction; }
    public Part getPart() { return part; }
    public void setPart(Part part) { this.part = part; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getTriggerKey() { return triggerKey; }
    public void setTriggerKey(String triggerKey) { this.triggerKey = triggerKey; }
    public User getRecipientUser() { return recipientUser; }
    public void setRecipientUser(User recipientUser) { this.recipientUser = recipientUser; }
    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }
    public NotificationChannel getChannel() { return channel; }
    public void setChannel(NotificationChannel channel) { this.channel = channel; }
    public NotificationStatus getStatus() { return status; }
    public void setStatus(NotificationStatus status) { this.status = status; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
